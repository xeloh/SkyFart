package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.Composable
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size

class ActionSetting(
    name: String,
    desc: String,
    override val default: () -> Unit = {}
) : RenderableSetting<() -> Unit>(name, desc) {

    override var value: () -> Unit = default

    var action: () -> Unit by this::value

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        Box {
            Button(name, rowWidth - INSET * 2, GuiTheme.ROW_HEIGHT - 4) { action() }.offset({ INSET }, { 2 })
        }.size(rowWidth, GuiTheme.ROW_HEIGHT).tooltip(description)
    }

    private companion object {
        const val INSET = 3
    }
}