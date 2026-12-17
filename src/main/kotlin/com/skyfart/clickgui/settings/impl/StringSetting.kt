package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.Composable
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch

class StringSetting(
    name: String,
    override val default: String = "",
    val length: Int = 32,
    desc: String,
    private val placeholder: String
) : RenderableSetting<String>(name, desc), Saving {

    private var text = default

    override var value: String
        get() = text
        set(value) {
            if (value.length <= length) text = value
        }

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        val innerWidth = rowWidth - GuiTheme.PADDING * 2
        Column {
            SettingRow(height = LABEL_HEIGHT)
            TextBox(watch { value }, { value = it }, placeholder, length).size(innerWidth, BOX_HEIGHT).offset({ GuiTheme.PADDING })
        }
    }

    override fun write(gson: Gson): JsonElement = JsonPrimitive(value)

    override fun read(element: JsonElement, gson: Gson) {
        element.asString?.let { value = it }
    }

    private companion object {
        const val LABEL_HEIGHT = 17
        const val BOX_HEIGHT = 20
    }
}