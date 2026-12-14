package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.Composable
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.hoverTint
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.clickgui.ui.shrinkOnHover
import com.skyfart.utils.Colors
import com.skyfart.ui.compose.*

@Composable
fun Button(
    text: String,
    width: Int,
    height: Int,
    textColor: Int = Colors.WHITE.rgba,
    shrink: Boolean = true,
    fill: (hover: Float) -> Int = { GuiTheme.surface.hoverTint(it) },
    onClick: () -> Unit,
): UiNode {
    val hover = rememberHover()
    val node = Box().size(width, height)
        .hoverable(hover)
        .clickable(onClick = onClick)
    if (shrink) node.shrinkOnHover(hover)
    return node
        .outlined { fill(hover.value) }
        .drawBehind { graphics -> graphics.textCentered(text, x, y, right, bottom, textColor) }
}