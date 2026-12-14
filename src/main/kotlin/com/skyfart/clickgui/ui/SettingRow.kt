package com.skyfart.clickgui.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.ui.compose.*

@Composable
fun RenderableSetting<*>.SettingRow(
    height: Int = GuiTheme.ROW_HEIGHT,
    trailing: @Composable (hovered: () -> Boolean) -> Unit = {},
): UiNode {
    val interaction = remember { InteractionSource() }
    return Box {
        val row = Row(GuiTheme.PADDING) { trailing { interaction.hovered } }
        row.offset({ GuiTheme.ROW_WIDTH - GuiTheme.PADDING - row.width }, { (height - row.height) / 2 })
    }
        .size(GuiTheme.ROW_WIDTH, height)
        .hoverable(interaction)
        .tooltip(description)
        .drawBehind { graphics -> graphics.textMiddle(name, x + GuiTheme.PADDING, y, bottom) }
}