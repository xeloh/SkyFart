package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import net.minecraft.ChatFormatting
import net.minecraft.world.scores.DisplaySlot

/**
 * Whether the player is on Hypixel SkyBlock, read from the sidebar scoreboard title ("SKYBLOCK"), the same signal
 * other SkyBlock mods use. Checked at most once a second.
 */
object SkyBlockLocation {
    private var lastCheck = 0L
    private var cached = false

    /** Set by the self-test to act as if the player were on SkyBlock. */
    @JvmField
    var forced = false

    val inSkyBlock: Boolean
        get() {
            if (forced) return true
            val now = System.currentTimeMillis()
            if (now - lastCheck >= 1000) {
                lastCheck = now
                cached = check()
            }
            return cached
        }

    private fun check(): Boolean {
        val scoreboard = mc.level?.scoreboard ?: return false
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return false
        val title = ChatFormatting.stripFormatting(objective.displayName.string) ?: return false
        return title.contains("SKYBLOCK", ignoreCase = true) || title.contains("SKIBLOCK", ignoreCase = true)
    }
}
