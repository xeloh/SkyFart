package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.utils.Colors
import com.skyfart.utils.render.roundedRectOutlined
import com.skyfart.ui.compose.LocalHost
import com.skyfart.ui.compose.Overlay
import com.skyfart.ui.compose.UiNode
import com.skyfart.ui.compose.drawBehind
import net.minecraft.network.chat.Component

@Composable
fun UiNode.tooltip(text: String, delayMillis: Int = 600): UiNode {
    if (text.isEmpty()) return this
    val host = LocalHost.current
    val rest = rememberHover(delayMillis)
    val lines = remember(text) { mc.font.split(Component.literal(text), 200) }
    val boxWidth = remember(lines) { (lines.maxOfOrNull { mc.font.width(it) } ?: 0) + 8 * 2 }
    val boxHeight = remember(lines) { lines.size * mc.font.lineHeight + 8 * 2 }
    return hoverable(rest).drawBehind {
        if (!rest.hovered || rest.value < 1f) return@drawBehind
        val boxX = (right + 10).coerceIn(0, (host.width - boxWidth).coerceAtLeast(0))
        val boxY = y.coerceIn(0, (host.height - boxHeight).coerceAtLeast(0))
        Overlay.defer { overlay ->
            overlay.roundedRectOutlined(boxX, boxY, boxX + boxWidth, boxY + boxHeight, GuiTheme.surface.rgba, GuiTheme.accent.rgba, 1.5f, GuiTheme.RADIUS)
            lines.forEachIndexed { index, line ->
                overlay.text(mc.font, line, boxX + 8, boxY + 8 + index * mc.font.lineHeight, Colors.WHITE.rgba, false)
            }
        }
    }
}
