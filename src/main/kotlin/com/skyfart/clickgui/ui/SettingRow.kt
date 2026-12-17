package com.skyfart.clickgui.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.ui.compose.*

@Composable
fun RenderableSetting<*>.SettingRow(
    height: Int = GuiTheme.ROW_HEIGHT,
    trailing: @Composable (hovered: () -> Boolean) -> Unit = {},
): UiNode {
    val rowWidth = LocalRowWidth.current
    val interaction = remember { InteractionSource() }
    val controls = remember { arrayOfNulls<UiNode>(1) }
    return Box {
        val row = Row(GuiTheme.PADDING) { trailing { interaction.hovered } }
        controls[0] = row
        row.offset({ rowWidth - GuiTheme.PADDING - row.width }, { (height - row.height) / 2 })
    }
        .size(rowWidth, height)
        .hoverable(interaction)
        .tooltip(description)
        .drawBehind { graphics ->
            // A long name never runs into the controls on the right.
            graphics.textMiddle(ellipsized(name, rowWidth - GuiTheme.PADDING * 3 - (controls[0]?.width ?: 0)), x + GuiTheme.PADDING, y, bottom)
        }
}