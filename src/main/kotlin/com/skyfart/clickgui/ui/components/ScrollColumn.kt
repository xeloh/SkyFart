package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.skyfart.utils.Colors
import com.skyfart.utils.render.roundedRect
import com.skyfart.ui.compose.*

/** A column that scrolls inside [viewport]. With [scrollbar], the last 4 pixels of [width] are left to the bar. */
@Composable
fun ScrollColumn(width: Int, viewport: () -> Int, spacing: Int = 0, scrollbar: Boolean = false, content: @Composable () -> Unit): UiNode {
    val scroll = remember { ScrollState() }
    val node = Box { Column(spacing, content).offset(y = { scroll.offset }) }
        .width(width)
        .height {
            val visible = viewport()
            scroll.maxScroll = height - visible
            visible
        }
        .clip()
        .onScroll { amount -> scroll.by(amount); true }
    if (scrollbar) node.drawBehind { graphics ->
        if (scroll.maxScroll <= 0) return@drawBehind
        val thumb = (height * height / (height + scroll.maxScroll)).coerceAtLeast(16)
        val top = y + (height - thumb) * -scroll.offset / scroll.maxScroll
        graphics.roundedRect(right - 4, top, right - 2, top + thumb, Colors.MINECRAFT_DARK_GRAY.rgba, 1f)
    }
    return node
}
