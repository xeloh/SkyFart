package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.Composable
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.hoverTint
import com.skyfart.clickgui.ui.animateProgress
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.clickgui.ui.shrinkOnHover
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.circle
import com.skyfart.utils.render.roundedRectClipped
import com.skyfart.ui.compose.*
import kotlin.math.roundToInt

@Composable
fun Switch(checked: Boolean, onClick: (() -> Unit)? = null): UiNode {
    val hover = rememberHover()
    val progress = animateProgress(checked, 200)
    return Box {
        Box().size(SWITCH_WIDTH, SWITCH_HEIGHT).outlined(SWITCH_CORNERS, 1.5f) { GuiTheme.surface.hoverTint(hover.value) }
        Canvas { graphics ->
            if (progress.value <= 0f) return@Canvas
            val fillRight = x + (SWITCH_WIDTH * progress.value).roundToInt()
            graphics.roundedRectClipped(x, y, right, bottom, x, y, fillRight, bottom, GuiTheme.switchFill.hoverTint(hover.value, 1.15f), SWITCH_CORNERS)
        }.size(SWITCH_WIDTH, SWITCH_HEIGHT)
        Canvas { graphics ->
            // Strict dark mode: silver fill when on, the knob stays white.
            val knob = Colors.WHITE.rgba
            graphics.circle(x + SWITCH_HEIGHT / 2, y + SWITCH_HEIGHT / 2, SWITCH_KNOB_RADIUS, knob)
        }
            .size(SWITCH_HEIGHT).offset(x = { ((SWITCH_WIDTH - SWITCH_HEIGHT).toFloat() * progress.value).roundToInt() })
    }.clickable(onClick = onClick).hoverable(hover).shrinkOnHover(hover)
}

const val SWITCH_HEIGHT = 16
private const val SWITCH_WIDTH = 24
private const val SWITCH_KNOB_RADIUS = (SWITCH_HEIGHT / 2 - 4).toFloat()
private val SWITCH_CORNERS = Corners(9f)