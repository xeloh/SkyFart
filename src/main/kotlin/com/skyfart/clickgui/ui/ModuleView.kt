package com.skyfart.clickgui.ui

import androidx.compose.runtime.*
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.Module
import com.skyfart.utils.Color.Companion.brighter
import com.skyfart.utils.Colors
import com.skyfart.ui.compose.*

@Composable
fun ModuleView(module: Module, search: () -> String) {
    val settings = remember { module.settings.values.filterIsInstance<RenderableSetting<*>>() }
    var expanded by remember { mutableStateOf(false) }

    // Merged modules are also found by what is inside them: "copy" finds Chat Tweaks, "fps" Performance HUD.
    AnimatedVisibility({ matchesSearch(module, search()) }, durationMillis = 150) {
        ModuleHeader(module) { if (settings.isNotEmpty()) expanded = !expanded }
        AnimatedVisibility(expanded, durationMillis = 250) {
            for (setting in settings) AnimatedVisibility(watch { setting.isVisible }) { setting.Content() }
        }
    }
}

internal fun matchesSearch(module: Module, search: String): Boolean =
    module.name.contains(search, true) || module.settings.values.any { it is RenderableSetting<*> && it.name.contains(search, true) }

@Composable
private fun ModuleHeader(module: Module, onExpand: () -> Unit) {
    val toggled = animateProgress { module.enabled }
    val hover = rememberHover()

    Box().size(GuiTheme.ROW_WIDTH, GuiTheme.ROW_HEIGHT)
        .hoverable(hover)
        .tooltip(module.description)
        .clickable(onRightClick = onExpand) { module.toggle() }
        .drawBehind { graphics ->
            // Strict dark mode: enabled rows stay charcoal (slightly lifted), with a left accent bar and white text.
            var color = blend(GuiTheme.background.rgba, GuiTheme.enabledRow.rgba, toggled.value)
            if (hover.value > 0f)
                color = blend(color, GuiTheme.enabledRow.brighter(1.25f).rgba, hover.value)
            graphics.fill(x, y, right, bottom, color)
            if (toggled.value > 0f) {
                val barHeight = ((height - 6) * toggled.value).toInt()
                val barTop = y + (height - barHeight) / 2
                graphics.fill(x, barTop, x + GuiTheme.ACCENT_BAR, barTop + barHeight, GuiTheme.accent.rgba)
            }
            val textColor = blend(GuiTheme.disabledText.rgba, Colors.WHITE.rgba, maxOf(toggled.value, hover.value * 0.5f))
            graphics.textCentered(module.name, x, y, right, bottom, textColor)
        }
}