package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.ServerStats

/** Shows the server's ticks per second as a movable HUD element (`/sf hud`). */
object TpsHud : Module(
    name = "TPS Display",
    category = Category.HUD,
    description = "Shows the server's ticks per second, measured from its time updates.",
) {
    private val showLabel by BooleanSetting("Show Label", true, desc = "Prefixes the number with \"TPS:\".")

    private val hud by TextHUD("TPS", "Server ticks per second.", toggleable = false, x = 0.01f, y = 0.10f, example = { text(20.0) }) {
        if (mc.level == null) null else text(ServerStats.tps)
    }

    private fun text(tps: Double?): String {
        val number = tps?.let { "%.1f".format(it) } ?: "…"
        return if (showLabel) "§7TPS: §f$number" else "§f$number"
    }
}
