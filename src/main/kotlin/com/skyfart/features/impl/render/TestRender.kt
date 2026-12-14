package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.DropdownSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color

/** Placeholder for the Render batch: exercises dropdowns, dependent settings and alpha colours. */
object TestRender : Module(
    name = "Test Render",
    category = Category.RENDER,
    description = "Placeholder render module for testing the ClickGUI.",
) {
    val fillColor by ColorSetting("Fill Color", Color(255, 255, 255, 0.35f), allowAlpha = true, desc = "Colour with an alpha channel.")
    val lineWidth by NumberSetting("Line Width", 2.0f, 0.5..5.0, 0.25, desc = "A float slider.", unit = "px")

    private val advanced by DropdownSetting("Advanced", false, desc = "Shows more settings.")
    val depthCheck by BooleanSetting("Depth Check", true, desc = "Only visible with Advanced expanded.").withDependency { advanced }
    val outlineColor by ColorSetting("Outline Color", Color(200, 200, 200), desc = "Only visible with Advanced expanded.").withDependency { advanced }
}
