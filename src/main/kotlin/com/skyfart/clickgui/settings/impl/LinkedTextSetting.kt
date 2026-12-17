package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.Composable
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch

/** A text box for a value that is stored somewhere else (not in the module config), read with [get] and changed with [set]. */
class LinkedTextSetting(
    name: String,
    desc: String,
    private val placeholder: String,
    private val length: Int,
    private val get: () -> String,
    private val set: (String) -> Unit,
) : RenderableSetting<String>(name, desc) {

    override val default: String = ""

    override var value: String
        get() = get.invoke()
        set(value) = set.invoke(value)

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        val innerWidth = rowWidth - GuiTheme.PADDING * 2
        Column {
            SettingRow(height = 17)
            TextBox(watch { value }, { value = it }, placeholder, length).size(innerWidth, 20).offset({ GuiTheme.PADDING })
        }
    }
}
