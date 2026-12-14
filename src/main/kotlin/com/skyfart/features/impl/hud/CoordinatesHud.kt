package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Shows your coordinates as a movable HUD element (`/sf hud`). */
object CoordinatesHud : Module(
    name = "Coordinates",
    category = Category.HUD,
    description = "Shows your coordinates.",
) {
    private val decimals by NumberSetting("Decimals", 0, 0..3, desc = "Decimal places shown.")

    private val hud by TextHUD("Coordinates", "Your current X / Y / Z.", toggleable = false, x = 0.01f, y = 0.06f, example = { format(-123.456, 70.0, 456.789) }) {
        val player = mc.player ?: return@TextHUD null
        format(player.x, player.y, player.z)
    }

    private fun format(x: Double, y: Double, z: Double): String {
        val pattern = "%.${decimals}f"
        return "§7XYZ: §f${pattern.format(x)} §7/ §f${pattern.format(y)} §7/ §f${pattern.format(z)}"
    }
}
