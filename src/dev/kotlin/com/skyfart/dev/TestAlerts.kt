package com.skyfart.dev

import com.skyfart.SkyFart.mc
import com.skyfart.dev.Simulator.command
import com.skyfart.dev.Simulator.later
import com.skyfart.dev.Simulator.say
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.dungeon.Mimic
import com.skyfart.features.impl.dungeon.RagnarockAlerts
import com.skyfart.features.impl.dungeon.boss.MaxorCrystals
import com.skyfart.features.impl.dungeon.boss.MelodyProgress
import com.skyfart.features.impl.dungeon.boss.WitherDragons
import com.skyfart.features.impl.dungeon.boss.WitherDragonsEnum
import com.skyfart.features.impl.kuudra.ChestCap
import com.skyfart.features.impl.kuudra.FreshTools
import com.skyfart.features.impl.kuudra.KuudraAlerts
import com.skyfart.features.impl.kuudra.NoPre
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.Supply
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.world.phys.Vec3

/**
 * Sets off single alerts (`/sf dev alert`, singleplayer only) with what sets them off on Hypixel: the chat line, mob,
 * particle, sound or block. So what you see is what the module does with your settings, and nothing if it is off.
 */
object TestAlerts {

    private val kuudra = DevTools.Location.T5
    private val f7 = DevTools.Location.F7

    /**
     * [location]: where it works, unless you pretend to be in another place that [fits]. [at]: where you have to be, or
     * null if it does not matter; it is asked with whether the location fits, as only then you may be there already.
     */
    enum class Alert(
        val id: String, val label: String, val module: Module, internal val location: DevTools.Location, internal val fits: (DevTools.Location) -> Boolean,
        internal val at: (Boolean) -> Vec3?, internal val run: () -> Unit,
    ) {
        PRE_SPOT("prespot", "Pre-Spot", NoPre, kuudra, { it.tier > 0 }, { SimulatorRuns.TRIANGLE }, {
            // Triangle's own crate is missing, the second one is there.
            SimulatorRuns.spots.forEach { Simulator.remove(SimulatorRuns.giantTag(it)) }
            SimulatorRuns.giant(Supply.Shop)
            say("[NPC] Elle: Head over to the main platform, I will join you when I get a bite!")
            later(30) { say("[NPC] Elle: Not again!") }
            later(60) { Simulator.remove(SimulatorRuns.giantTag(Supply.Shop)) }
        }),
        FRESH("fresh", "Fresh Tools", FreshTools, kuudra, { it.tier > 0 }, { null }, { say(SimulatorRuns.FRESH) }),
        MANA_DRAIN("manadrain", "Mana Drain", KuudraAlerts, kuudra, { it.tier > 0 }, { null }, { say(TestItems.EXTREME_FOCUS) }),
        DROPSHIP("dropship", "Dropship", KuudraAlerts, kuudra, { it.tier > 0 }, { Vec3(-101.5, 79.0, -105.5) }, {
            Simulator.mob("ghast", Vec3(-101.0, 90.0, -90.0), tag = DROPSHIP_TAG)
            later(100) { Simulator.remove(DROPSHIP_TAG) }
        }),
        TENTACLE("tentacle", "Tentacle", KuudraAlerts, kuudra, { it.tier > 0 }, { null }, SimulatorRuns::danger),
        CHEST_CAP("chestcap", "60-Chest Cap", ChestCap, kuudra, { it.tier > 0 }, { null }, {
            // A count of its own, so yours stays as it is.
            mc.execute { ChestCap.testCount = 59 }
            later(5) { say("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!") }
            later(60) { say(SimulatorRuns.RUN_END) }
        }),
        MIMIC("mimic", "Mimic", Mimic, f7, { it.floor?.floorNumber in 6..7 }, { fits -> if (fits && DungeonUtils.inClear) null else SimulatorRuns.CLEAR }, {
            mc.execute { DungeonListener.dungeonStats.mimicKilled = false }
            val position = Simulator.player.position().add(Simulator.player.lookAngle.multiply(1.0, 0.0, 1.0).scale(3.0))
            Simulator.mob("zombie", position, "IsBaby:1b", tag = MIMIC_TAG)
            later(20) { command("kill @e[tag=$MIMIC_TAG]") }
        }),
        CRYSTALS("crystals", "Crystals", MaxorCrystals, f7, { it.floor?.floorNumber == 7 }, { fits -> if (fits && DungeonUtils.inBoss && DungeonUtils.getF7Phase() == M7Phases.P1) null else SimulatorRuns.MAXOR }, {
            say("${Simulator.selfName} picked up an Energy Crystal!")
            later(30) { say("1/2 Energy Crystals are now active!") }
            later(70) { say("2/2 Energy Crystals are now active!") }
            later(110) { say("[BOSS] Maxor: YOU TRICKED ME!") }
        }),
        MELODY("melody", "Melody", MelodyProgress, f7, { it.floor != null }, { null }, { say("Party > [MVP+] SimArcher: Melody 67%") }),
        DRAGONS("dragons", "Dragons", WitherDragons, DevTools.Location.M7, { it.floor?.floorNumber == 7 }, { fits -> if (fits && DungeonUtils.inBoss && DungeonUtils.getF7Phase() == M7Phases.P5) null else SimulatorRuns.DRAGONS }, {
            SimulatorRuns.dragon(WitherDragonsEnum.Red)
            later(40) { SimulatorRuns.dragon(WitherDragonsEnum.Blue) }
        }),
        RAGNAROCK("ragnarock", "Ragnarock", RagnarockAlerts, f7, { true }, { null }, {
            val problem = TestItems.give(Simulator.player, TestItems.TestItem.RAGNAROCK)
            if (problem != null) mc.execute { modMessage(problem) } else later(10) { TestItems.castRagnarock(Simulator.player) }
        }),
    }

    private const val DROPSHIP_TAG = "skyfart_dropship"
    private const val MIMIC_TAG = "skyfart_mimic"

    fun simulate(alert: Alert) {
        val module = alert.module
        val menu = if (module.category == Category.KUUDRA) "/sf kuudra" else "/sf dungeon"
        when {
            mc.singleplayerServer == null -> return modMessage("§7The test alerts only work in a singleplayer world.")
            !module.switchedOn -> modMessage("§e${module.name} is off, so nothing will show. Turn it on in $menu.")
            !module.enabled -> modMessage("§eThe Master Switch in $menu is off, so nothing will show.")
            alert == Alert.MANA_DRAIN && module.settings[KuudraAlerts.MANA_DRAIN]?.value == false ->
                modMessage("§eMana Drain is deprecated and off. Turn it on in the settings of Kuudra Alerts to see it.")
        }
        val fits = alert.fits(DevTools.location)
        if (!fits && Simulator.run != null) return modMessage("§7${alert.label} needs ${alert.location.label}, but a run is on. Stop it first.")
        Simulator.alert(if (fits) null else alert.location, alert.at(fits), alert.run)
    }
}
