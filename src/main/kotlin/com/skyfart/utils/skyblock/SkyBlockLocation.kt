package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import com.skyfart.dev.DevTools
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
            if (forced || DevTools.location != DevTools.Location.REAL) return true
            val now = System.currentTimeMillis()
            if (now - lastCheck >= 1000) {
                lastCheck = now
                cached = check()
            }
            return cached
        }

    enum class Area { DUNGEON, KUUDRA, GARDEN, OTHER }

    private var lastAreaCheck = 0L
    private var cachedArea = Area.OTHER

    /** Where on SkyBlock the player is, from the sidebar (checked at most once a second). */
    val area: Area
        get() {
            when (DevTools.location.island) {
                Island.Dungeon -> return Area.DUNGEON
                Island.Kuudra -> return Area.KUUDRA
                Island.Garden -> return Area.GARDEN
                else -> Unit
            }
            val now = System.currentTimeMillis()
            if (now - lastAreaCheck >= 1000) {
                lastAreaCheck = now
                cachedArea = readArea()
            }
            return cachedArea
        }

    val inDungeon: Boolean get() = area == Area.DUNGEON
    val inKuudra: Boolean get() = area == Area.KUUDRA
    val inGarden: Boolean get() = area == Area.GARDEN

    /** The zone named in the sidebar, such as `Village` or `The Catacombs (F7)`, or null. */
    val zone: String?
        get() = if (DevTools.location != DevTools.Location.REAL) DevTools.location.zone else if (!inSkyBlock) null else SlayerTracker.sidebarLines()
            .firstOrNull { it.startsWith("⏣") || it.startsWith("ф") }
            ?.drop(1)?.filterNot { it.isSurrogate() }?.trim()?.ifEmpty { null }

    private fun readArea(): Area {
        if (!inSkyBlock) return Area.OTHER
        val lines = SlayerTracker.sidebarLines()
        return when {
            lines.any { it.contains("The Catacombs") } -> Area.DUNGEON
            lines.any { it.contains("Kuudra's Hollow") } -> Area.KUUDRA
            // On a plot the sidebar names the plot: "Plot - 5".
            lines.any { it.contains("The Garden") || plot.containsMatchIn(it) } || tabAreaIsGarden() -> Area.GARDEN
            else -> Area.OTHER
        }
    }

    private val plot = Regex("\\bPlot - ")

    /** The tab list's "Area: Garden" line. */
    private fun tabAreaIsGarden(): Boolean = mc.connection?.onlinePlayers?.any { info ->
        info.tabListDisplayName?.string?.let(ChatFormatting::stripFormatting)?.trim() == "Area: Garden"
    } == true

    private fun check(): Boolean {
        val scoreboard = mc.level?.scoreboard ?: return false
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return false
        val title = ChatFormatting.stripFormatting(objective.displayName.string) ?: return false
        return title.contains("SKYBLOCK", ignoreCase = true) || title.contains("SKIBLOCK", ignoreCase = true)
    }
}
