package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.ServerStats

/**
 * Shows your ping as a movable HUD element (`/sf hud`). While shown, a vanilla ping request (the one the F3 chart
 * uses) is sent every two seconds and its round trip is shown; before the first answer the tab-list latency is used.
 */
object PingHud : Module(
    name = "Ping Display",
    category = Category.HUD,
    description = "Shows your ping to the server in milliseconds.",
) {
    private val showLabel by BooleanSetting("Show Label", true, desc = "Prefixes the number with \"Ping:\".")

    private val hud by TextHUD("Ping", "Your ping in milliseconds.", toggleable = false, x = 0.01f, y = 0.14f, example = { text(42) }) {
        if (mc.level == null || mc.player == null) return@TextHUD null
        ServerStats.wantPing = true
        text(ServerStats.ping)
    }

    private fun text(ping: Long?): String {
        val number = ping?.let { "$it ms" } ?: "…"
        return if (showLabel) "§7Ping: §f$number" else "§f$number"
    }

    private fun text(ping: Int) = text(ping.toLong())
}
