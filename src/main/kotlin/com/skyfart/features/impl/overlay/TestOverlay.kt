package com.skyfart.features.impl.overlay

import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.render.roundedRect
import com.skyfart.utils.render.text
import net.minecraft.client.gui.GuiGraphicsExtractor

/** Test overlay: a custom-drawn HUD element (rounded box) to check HUD editor dragging and scaling. */
object TestOverlay : Module(
    name = "Test Overlay",
    category = Category.OVERLAY,
    description = "Placeholder overlay drawn as a rounded box.",
) {
    private val title by StringSetting("Title", "SkyFart", 24, desc = "Text shown in the box.", placeholder = "Title")
    private val boxColor by ColorSetting("Box Color", Color(26, 26, 26, 0.75f), allowAlpha = true, desc = "Background of the box.")

    private val hud by HUD("Test Box", "A rounded box with a title.", toggleable = false, x = 0.5f, y = 0.05f, example = { draw() }) { draw() }

    private fun GuiGraphicsExtractor.draw(): Pair<Int, Int> {
        val width = mc.font.width(title).coerceAtLeast(40) + 12
        val height = 20
        roundedRect(0, 0, width, height, boxColor.rgba, GuiTheme.RADIUS)
        text(title, 6, 6)
        return width to height
    }
}
