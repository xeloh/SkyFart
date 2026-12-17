package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.*
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.AnimatedVisibility
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.animateProgress
import com.skyfart.clickgui.ui.components.*
import com.skyfart.ui.Easing
import com.skyfart.ui.compose.*
import com.skyfart.utils.Colors
import net.minecraft.resources.Identifier
import kotlin.math.PI

/**
 * An order of fixed entries, first is most important: opens to a list whose rows are dragged, or moved with their
 * arrows. Saved as entry names.
 *
 * The list is replaced on every change rather than modified, so it can be read from any thread.
 */
class OrderSetting<E : Enum<E>>(
    name: String,
    override val default: List<E>,
    desc: String,
    private val label: (E) -> String = { it.label },
) : RenderableSetting<List<E>>(name, desc), Saving {

    @Volatile
    override var value: List<E> = default

    internal var expanded by mutableStateOf(false)

    /** Moves the entry at [from] to [to]; the ones in between make room. */
    fun move(from: Int, to: Int) {
        if (from == to || from !in value.indices || to !in value.indices) return
        value = value.toMutableList().apply { add(to, removeAt(from)) }
    }

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        val listWidth = rowWidth - GuiTheme.PADDING * 2
        var dragged by remember { mutableIntStateOf(-1) }
        val shown = watch { value }
        OnDismiss { dragged = -1 }

        Column {
            SettingRow { hovered ->
                val turn = animateProgress(200, Easing.EASE_IN_OUT) { expanded }
                Icon(CHEVRON, CHEVRON_SIZE, hovered = hovered, rotation = { turn.value * QUARTER_TURN }, onClick = { expanded = !expanded })
            }
            AnimatedVisibility(expanded) {
                Column {
                    Column {
                        shown.forEachIndexed { index, entry ->
                            key(entry) { Entry(entry, index, shown.lastIndex, listWidth) { dragged == index } }
                        }
                    }
                        .offset({ GuiTheme.PADDING })
                        .background()
                        .tag(this@OrderSetting)
                        .pointerInput(
                            onDrag = { event ->
                                val target = ((event.y() - y) / ENTRY_HEIGHT).toInt().coerceIn(value.indices)
                                if (dragged >= 0 && target != dragged) {
                                    move(dragged, target)
                                    dragged = target
                                }
                            },
                            onRelease = { dragged = -1 },
                        ) { event ->
                            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return@pointerInput false
                            dragged = ((event.y() - y) / ENTRY_HEIGHT).toInt().coerceIn(value.indices)
                            true
                        }
                    Gap(3)
                    Box {
                        Button("Reset Order", listWidth, RESET_HEIGHT) { reset() }.at(GuiTheme.PADDING, 0)
                    }.size(rowWidth, RESET_HEIGHT + 4)
                }.width(rowWidth)
            }
        }
    }

    @Composable
    private fun Entry(entry: E, index: Int, last: Int, width: Int, dragged: () -> Boolean) = Box {
        val arrows = width - 2 * (ARROW_WIDTH + 2)
        if (index > 0) Button("▲", ARROW_WIDTH, ARROW_HEIGHT) { move(index, index - 1) }.at(arrows, 2)
        if (index < last) Button("▼", ARROW_WIDTH, ARROW_HEIGHT) { move(index, index + 1) }.at(arrows + ARROW_WIDTH + 2, 2)
    }.size(width, ENTRY_HEIGHT).drawBehind { graphics ->
        if (dragged()) graphics.fill(x, y, right, bottom, GuiTheme.accent.rgba)
        graphics.textMiddle("§7${index + 1}.", x + 5, y, bottom)
        graphics.textMiddle(ellipsized(label(entry), width - NAME_X - 2 * (ARROW_WIDTH + 2) - 4), x + NAME_X, y, bottom, Colors.WHITE.rgba)
    }

    override fun write(gson: Gson): JsonElement = JsonArray().apply { value.forEach { add(it.name) } }

    /** Unknown and repeated names are ignored, and entries the file does not have go last, in their default order. */
    override fun read(element: JsonElement, gson: Gson) {
        if (!element.isJsonArray) return
        val saved = element.asJsonArray.filter { it.isJsonPrimitive }.mapNotNull { name -> default.find { it.name == name.asString } }
        value = (saved + default).distinct()
    }

    private companion object {
        val CHEVRON: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "textures/chevron.png")
        const val QUARTER_TURN = (PI / 2).toFloat()
        const val CHEVRON_SIZE = 15
        const val ENTRY_HEIGHT = 16
        const val NAME_X = 20
        const val ARROW_WIDTH = 14
        const val ARROW_HEIGHT = 12
        const val RESET_HEIGHT = 15
    }
}
