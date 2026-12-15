package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.ServerStats

/**
 * Your FPS, the server's TPS and your ping, each a HUD element of its own with its own switch (`/sf hud`). While the
 * ping is shown, a vanilla ping request (the one the F3 chart uses) is sent every two seconds and its round trip is
 * shown; before the first answer the tab-list latency is used.
 */
object PerformanceHud : Module(
    name = "Performance HUD",
    category = Category.HUD,
    description = "Shows your FPS, the server's TPS and your ping. Each has its own switch and position.",
) {
    override val legacyNames: List<String> get() = listOf("FPS Display", "TPS Display", "Ping Display")
    override val legacySwitches: Map<String, String> get() = mapOf("FPS Display" to "FPS", "TPS Display" to "TPS", "Ping Display" to "Ping")

    private val labels by BooleanSetting("Labels", true, desc = "Writes \"FPS:\", \"TPS:\" and \"Ping:\" before the numbers.")

    init {
        val elements = listOf(
            TextHUD("FPS", "Your frames per second.", x = 0.01f, y = 0.02f, example = { text("FPS", "144") }) {
                text("FPS", "${mc.fps}")
            },
            TextHUD("TPS", "The server's ticks per second, measured from its time updates.", x = 0.01f, y = 0.10f, example = { text("TPS", "20.0") }) {
                if (mc.level == null) null else text("TPS", ServerStats.tps?.let { "%.1f".format(it) })
            },
            TextHUD("Ping", "Your ping to the server in milliseconds.", x = 0.01f, y = 0.14f, example = { text("Ping", "42 ms") }) {
                if (mc.level == null || mc.player == null) return@TextHUD null
                ServerStats.wantPing = true
                text("Ping", ServerStats.ping?.let { "$it ms" })
            },
        )
        for (element in elements) {
            element.value.enabled = true
            +element
        }
    }

    private fun text(label: String, value: String?) = (if (labels) "§7$label: §f" else "§f") + (value ?: "…")
}
