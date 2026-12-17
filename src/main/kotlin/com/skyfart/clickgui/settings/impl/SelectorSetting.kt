package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.*
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.AnimatedVisibility
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.Gap
import com.skyfart.clickgui.ui.components.Pill
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.utils.Colors
import com.skyfart.utils.capitalizeFirst
import com.skyfart.utils.render.roundedOutline
import com.skyfart.ui.compose.*

val Enum<*>.label: String
    get() = toString().takeIf { it != name }
        ?: name.split('_').joinToString(" ") { it.lowercase().capitalizeFirst() }

class SelectorSetting<E : Enum<E>>(
    name: String,
    override val default: E,
    desc: String,
    val options: List<E> = default.declaringJavaClass.enumConstants.asList()
) : RenderableSetting<E>(name, desc), Saving {

    override var value: E = default

    fun cycle() {
        value = options[(options.indexOf(value) + 1) % options.size]
    }

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        val listWidth = (rowWidth - LIST_INSET * 2).coerceAtMost(MAX_LIST_WIDTH)
        var expanded by remember { mutableStateOf(false) }
        OnDismiss { expanded = false }

        Column {
            SettingRow { Pill({ value.label }, onClick = { expanded = !expanded }, onRightClick = ::cycle) }
            AnimatedVisibility(expanded) {
                Column {
                    Gap(1)
                    Column {
                        options.forEachIndexed { index, option ->
                            Option(option, listWidth, last = index == options.lastIndex) {
                                value = option
                                expanded = false
                            }
                        }
                    }
                        .width(listWidth).offset({ rowWidth - LIST_INSET - listWidth })
                        .background()
                    Gap(LIST_INSET)
                }.width(rowWidth)
            }
        }
    }

    @Composable
    private fun Option(option: E, width: Int, last: Boolean, onClick: () -> Unit) = Box().size(width, OPTION_HEIGHT)
        .clickable(onClick = onClick).drawBehind { graphics ->
            if (!last) graphics.fill(x + SEPARATOR_INSET, bottom, right - SEPARATOR_INSET, bottom + 1, Colors.MINECRAFT_DARK_GRAY.rgba)
            if (Pointer.isOver(x, y, width, height)) graphics.roundedOutline(x, y, right, bottom + 1, GuiTheme.accent.rgba, 1.5f, GuiTheme.RADIUS)
            graphics.textCentered(option.label, x, y, right, bottom)
        }

    override fun write(gson: Gson): JsonElement = JsonPrimitive(value.name)

    override fun read(element: JsonElement, gson: Gson) {
        val saved = element.asString ?: return
        value = options.firstOrNull { it.name == saved }
            ?: options.firstOrNull { it.label.equals(saved, ignoreCase = true) }
            ?: return
    }

    private companion object {
        const val OPTION_HEIGHT = 16
        const val MAX_LIST_WIDTH = 180
        const val LIST_INSET = 4
        const val SEPARATOR_INSET = 10
    }
}