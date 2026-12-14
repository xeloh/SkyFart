package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.hoverTint
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.utils.Colors
import com.skyfart.ui.compose.Canvas
import com.skyfart.ui.compose.UiNode
import com.skyfart.ui.compose.clickable

@Composable
fun Pill(
    text: () -> String,
    color: () -> Int = { Colors.WHITE.rgba },
    onClick: (() -> Unit)? = null,
    onRightClick: (() -> Unit)? = null
): UiNode {
    val hover = rememberHover()
    return Canvas(size = { mc.font.width(text()) + GuiTheme.PADDING * 2 to PILL_HEIGHT }) { graphics ->
        graphics.textMiddle(text(), x + GuiTheme.PADDING, y, bottom, color())
    }
        .clickable(onRightClick = onRightClick, onClick = onClick)
        .hoverable(hover)
        .outlined { GuiTheme.surface.hoverTint(hover.value, 1.2f) }
}

@Composable
fun Pill(text: String, onClick: (() -> Unit)? = null, onRightClick: (() -> Unit)? = null): UiNode {
    val current = rememberUpdatedState(text)
    return Pill({ current.value }, onClick = onClick, onRightClick = onRightClick)
}

private const val PILL_HEIGHT = 17