package com.skyfart.dev

import com.google.gson.GsonBuilder
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.events.FloorEnterEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.core.EventBus
import com.skyfart.events.core.EventPriority
import com.skyfart.events.core.on
import com.skyfart.utils.DevHooks
import com.skyfart.utils.skyblock.Island
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.LocationUtils
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.Floor
import java.io.File

/**
 * The developer tools behind `/sf dev`, all off by default and saved in `config/skyfart/dev_tools.json`:
 *
 * - **Location**: SkyFart acts as if you were on that floor, Kuudra tier or in the Garden. Only in singleplayer
 *   worlds; on a server the real location always counts.
 * - **Simulator**, **Simulate Alert** and **Test Items**: see [Simulator], [TestAlerts] and [TestItems]. Nothing of it is saved.
 * - **Packet log** and **Mask Outbound Actions**: see [PacketMonitor].
 */
object DevTools {

    /** [id] is what `/sf dev location` takes. */
    enum class Location(val id: String, val label: String, val island: Island?, val floor: Floor? = null, val tier: Int = 0) {
        REAL("none", "None / Real", null),
        F1("f1", "F1", Island.Dungeon, Floor.F1), F2("f2", "F2", Island.Dungeon, Floor.F2), F3("f3", "F3", Island.Dungeon, Floor.F3),
        F4("f4", "F4", Island.Dungeon, Floor.F4), F5("f5", "F5", Island.Dungeon, Floor.F5), F6("f6", "F6", Island.Dungeon, Floor.F6),
        F7("f7", "F7", Island.Dungeon, Floor.F7),
        M1("m1", "M1", Island.Dungeon, Floor.M1), M2("m2", "M2", Island.Dungeon, Floor.M2), M3("m3", "M3", Island.Dungeon, Floor.M3),
        M4("m4", "M4", Island.Dungeon, Floor.M4), M5("m5", "M5", Island.Dungeon, Floor.M5), M6("m6", "M6", Island.Dungeon, Floor.M6),
        M7("m7", "M7", Island.Dungeon, Floor.M7),
        T1("t1", "T1", Island.Kuudra, tier = 1), T2("t2", "T2", Island.Kuudra, tier = 2), T3("t3", "T3", Island.Kuudra, tier = 3),
        T4("t4", "T4", Island.Kuudra, tier = 4), T5("t5", "T5", Island.Kuudra, tier = 5),
        GARDEN("garden", "The Garden", Island.Garden);

        /** What [DevHooks] tells the rest of SkyFart. */
        val place: DevHooks.Place? by lazy { island?.let { DevHooks.Place(it, zone) } }

        /** As the sidebar names the place. */
        val zone: String
            get() = when {
                floor != null -> "The Catacombs ($floor)"
                tier > 0 -> "Kuudra's Hollow (T$tier)"
                else -> label
            }
    }

    private class Saved(
        val location: String? = null,
        val logPackets: Boolean = false,
        val logVanilla: Boolean = false,
        val maskActions: Boolean = false,
    )

    private val file = File(SkyFart.configDir, "dev_tools.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    @Volatile
    private var chosen = Location.REAL

    /** The location picked in the menu. It only counts in singleplayer, see [location]. */
    var picked: Location
        get() = chosen
        set(value) {
            chosen = value
            save()
            // Like a real change of server: everything starts over, then the handler below sets the new place.
            if (mc.level != null && mc.hasSingleplayerServer()) LevelEvent.Load.postAndCatch()
        }

    /** The location to act on, [Location.REAL] outside singleplayer worlds. */
    @JvmStatic
    val location: Location get() = if (chosen != Location.REAL && mc.hasSingleplayerServer()) chosen else Location.REAL

    fun init() {
        load()
        Simulator.init()
        // After everything that resets itself when a world loads.
        on<LevelEvent.Load>(EventPriority.LOWEST) { if (location != Location.REAL) apply() }
        EventBus.subscribe(this)
    }

    private fun apply() {
        if (mc.level == null || !mc.hasSingleplayerServer()) return
        LocationUtils.spoof(chosen.island)
        KuudraUtils.spoofTier(chosen.tier)
        DungeonListener.floor = chosen.floor
        chosen.floor?.let { FloorEnterEvent(it).postAndCatch() }
        DungeonUtils.updateScore()
    }

    private fun load() {
        val saved = runCatching { if (file.isFile) gson.fromJson(file.readText(), Saved::class.java) else null }
            .onFailure { SkyFart.logger.warn("Could not read ${file.name}", it) }
            .getOrNull() ?: return
        chosen = Location.entries.firstOrNull { it.id == saved.location } ?: Location.REAL
        PacketMonitor.restore(saved.logPackets, saved.logVanilla, saved.maskActions)
    }

    fun save() {
        runCatching { file.writeText(gson.toJson(Saved(chosen.id, PacketMonitor.log, PacketMonitor.logVanilla, PacketMonitor.mask))) }
            .onFailure { SkyFart.logger.warn("Could not save ${file.name}", it) }
    }
}
