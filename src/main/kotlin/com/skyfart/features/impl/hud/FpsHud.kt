package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Test HUD element: drag/scale it in the HUD editor (`/sf hud`). */
object FpsHud : Module(
    name = "FPS Display",
    category = Category.HUD,
    description = "Shows your frames per second.",
) {
    private val showLabel by BooleanSetting("Show Label", true, desc = "Prefixes the number with \"FPS:\".")

    private val hud by TextHUD("FPS", "Your current frames per second.", toggleable = false, x = 0.01f, y = 0.02f, example = { text(144) }) {
        text(mc.fps)
    }

    private fun text(fps: Int) = if (showLabel) "§7FPS: §f$fps" else "§f$fps"
}
