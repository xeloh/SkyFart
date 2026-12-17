package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.*
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.animateProgress
import com.skyfart.clickgui.ui.components.draggable
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.circle
import com.skyfart.utils.render.roundedRect
import com.skyfart.utils.render.roundedRectClipped
import com.skyfart.ui.compose.*
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Setting that lets you pick a number between a range.
 * @author Stivais, Aton
 */
@Suppress("UNCHECKED_CAST")
class NumberSetting<E>(
    name: String,
    override val default: E = 1.0 as E,
    range: ClosedFloatingPointRange<Double>,
    increment: Number = 1,
    desc: String,
    private val unit: String = ""
) : RenderableSetting<E>(name, desc), Saving where E : Number, E : Comparable<E> {

    constructor(
        name: String,
        default: E,
        range: IntRange,
        increment: Number = 1,
        desc: String,
        unit: String = ""
    ) : this(name, default, range.first.toDouble()..range.last.toDouble(), increment, desc, unit)

    private fun Double.asE(): E = when (default) {
        is Int -> roundToInt()
        is Long -> roundToLong()
        is Float -> toFloat()
        else -> this
    } as E

    private val step = increment.toDouble()
    private val minimum = range.start
    private val maximum = range.endInclusive

    private var current = default

    override var value: E
        get() = current
        set(value) {
            current = (round(value.toDouble() / step) * step).coerceIn(minimum, maximum).asE()
            display = format(current)
        }

    var display: String = format(default)
        private set

    init {
        value = default
    }

    var percent: Float
        get() = ((value.toDouble() - minimum) / (maximum - minimum)).toFloat()
        set(percent) {
            value = (minimum + percent.coerceIn(0f, 1f) * (maximum - minimum)).asE()
        }

    private fun format(value: E): String {
        val current = value.toDouble()
        return if (current % 1.0 == 0.0) "${current.toInt()}$unit"
        else "${(current * 100).roundToInt() / 100.0}$unit"
    }

    fun nudge(steps: Int) {
        value = (value.toDouble() + steps * step).coerceIn(minimum, maximum).asE()
    }

    /** The value as typed text, without the unit. */
    private fun plain(): String {
        val current = value.toDouble()
        return if (current % 1.0 == 0.0) current.toLong().toString() else ((current * 1000).roundToLong() / 1000.0).toString()
    }

    /**
     * Sets the value from typed text. The value is clamped to the range (and rounded to the step), so typing `100`
     * where the maximum is `1` gives `1`. Returns false if the text is not a number.
     */
    fun setFromText(text: String): Boolean {
        val number = text.trim().removeSuffix(unit).trim().replace(',', '.').toDoubleOrNull() ?: return false
        if (number.isNaN()) return false
        value = number.coerceIn(minimum, maximum).asE()
        return true
    }

    private class EditSession {
        var active = false
    }

    /**
     * The value row and the slider. Double-click the value to type a number: Enter or a click elsewhere sets it,
     * Escape cancels.
     */
    @Composable
    override fun Content() {
        val innerWidth = LocalRowWidth.current - GuiTheme.PADDING * 2
        val host = LocalHost.current
        var editing by remember { mutableStateOf(false) }
        var draft by remember { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        val session = remember { EditSession() }

        fun finish(commit: Boolean) {
            if (!session.active) return
            session.active = false
            if (commit) setFromText(draft)
            editing = false
        }

        LaunchedEffect(editing) { if (editing) host.focus(focus) }

        Column {
            SettingRow(height = 18) {
                if (editing) {
                    Box {
                        TextBox(
                            draft, { draft = it }, maxLength = 16, centered = true, radius = 3f,
                            filter = { typed -> typed.filter { it.isDigit() || it == '.' || it == ',' || it == '-' } },
                            focusRequester = focus,
                            onFocusChanged = { focused -> if (!focused) finish(commit = true) },
                        ).size(EDIT_WIDTH, EDIT_HEIGHT).apply { blurOnOutsideClick = true }
                    }.onKey { event ->
                        when (event.key) {
                            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> finish(commit = true)
                            InputConstants.KEY_ESCAPE -> finish(commit = false)
                        }
                        // Keep every key in the box while editing, so the slider's arrow and +/- keys don't fire.
                        true
                    }
                } else {
                    Text({ display })
                }
            }.clickable {
                if (Pointer.doubleClick && !editing) {
                    draft = plain()
                    session.active = true
                    editing = true
                }
            }
            Slider(watch { percent }, { percent = it }).size(innerWidth, 11).offset({ GuiTheme.PADDING })
        }
            .onKey { event ->
                val steps = when (event.key) {
                    InputConstants.KEY_RIGHT, InputConstants.KEY_EQUALS -> 1
                    InputConstants.KEY_LEFT, InputConstants.KEY_MINUS -> -1
                    else -> return@onKey false
                }
                nudge(steps)
                true
            }
    }

    override fun write(gson: Gson): JsonElement = JsonPrimitive(value)

    override fun read(element: JsonElement, gson: Gson) {
        element.asNumber?.let { value = it.toDouble().asE() }
    }
}

@Composable
/** The ClickGUI slider: [value] and the new value from a drag are 0..1. */
fun Slider(value: Float, onValueChange: (Float) -> Unit): UiNode {
    val interaction = remember { InteractionSource() }
    var dragging by remember { mutableStateOf(false) }
    val fill = remember { Animatable(value) }
    SideEffect { if (dragging) fill.snapTo(value) else fill.animateTo(value, 200) }
    val knob = animateProgress { dragging || interaction.hovered }

    return Canvas { graphics ->
        val top = y + (height - TRACK_HEIGHT) / 2
        graphics.roundedRect(x, top, right, top + TRACK_HEIGHT, GuiTheme.surface.rgba, TRACK_CORNERS)

        val filled = (fill.value * width).roundToInt()
        if (filled > 0) graphics.roundedRectClipped(x, top, right, top + TRACK_HEIGHT, x, top, x + filled, top + TRACK_HEIGHT, GuiTheme.accent.rgba, TRACK_CORNERS)
        // Grey & white theme: a dark ring keeps the white knob visible against the white fill.
        val knobRadius = 4f + 1.5f * knob.value
        graphics.circle(x + filled, top + TRACK_HEIGHT / 2, knobRadius + 1f, GuiTheme.background.rgba)
        graphics.circle(x + filled, top + TRACK_HEIGHT / 2, knobRadius, Colors.WHITE.rgba)
    }
        .hoverable(interaction)
        .draggable(onDrag = { dragging = true }, onRelease = { dragging = false }) { x, _ -> onValueChange(x) }
        .onFocusChanged { if (!it) dragging = false }
}

private const val TRACK_HEIGHT = 6
private const val EDIT_WIDTH = 44
private const val EDIT_HEIGHT = 14
private val TRACK_CORNERS = Corners(3f)