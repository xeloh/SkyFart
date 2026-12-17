package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.PersonalBest
import com.skyfart.utils.alert
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import com.skyfart.utils.toFixed
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.world.entity.EntityTypes
import kotlin.math.hypot

/**
 * Maxor's Energy Crystals: an alert as they are placed, a reminder while you carry one, the time you took, and when the
 * next ones spawn. The chat lines, the 34 tick respawn and the placement check come from LayBalt-QOL's Maxor's Crystals
 * (The Unlicense).
 */
object MaxorCrystals : Module(
    name = "Maxor Crystals",
    category = Category.DUNGEONS,
    description = "F7/M7: alerts when the Energy Crystals are placed and reminds you while you carry one."
) {
    private val placedAlert by BooleanSetting("Placed Alert", true, desc = "Title and sound when a crystal is placed (1/2, then 2/2).")
    private val placeTime by BooleanSetting("Place Time", true, desc = "Tells you (only you) how long you took to place your crystal, with your best time.")
    private val carryHud by TextHUD("Carry Reminder", "Shown while an Energy Crystal is in your hotbar.", example = { "§e§l⚠ §b§lCrystal §e§l⚠" }) {
        if (DungeonUtils.getF7Phase() == M7Phases.P1 && carrying()) "§e§l⚠ §b§lCrystal §e§l⚠" else null
    }
    private val spawnHud by TextHUD("Crystal Spawn Timer", "Time until new crystals spawn after Maxor was hit by the beam.", example = { "§bCrystals: §f1.70s" }) {
        val left = spawnTick - ServerTick.now
        if (spawnTick >= 0 && left > 0) "§bCrystals: §f${(left / 20f).toFixed()}s" else null
    }

    val best = PersonalBest(this, "Crystal Best")

    private val pickupRegex = Regex("^(\\w+) picked up an Energy Crystal!")
    private val activeRegex = Regex("^(\\d)/(\\d) Energy Crystals are now active!$")
    private val spawnRegex = Regex("^\\[BOSS] Maxor: (?:THAT BEAM! IT HURTS! IT HURTS!!|YOU TRICKED ME!)$")

    @Volatile private var pickedUpAt = 0L
    private var spawnTick = -1L

    init {
        on<MessageEvent.Chat> {
            if (!DungeonUtils.isFloor(7) || !DungeonUtils.inBoss) return@on
            if (pickupRegex.find(message)?.groupValues?.get(1) == mc.player?.gameProfile?.name) pickedUpAt = System.currentTimeMillis()
            if (spawnRegex.matches(message)) spawnTick = ServerTick.now + 34
            if (placedAlert) activeRegex.find(message)?.destructured?.let { (active, total) ->
                alert(if (active == total) "§a§lCrystals Placed!" else "§b§lCrystal §f$active§7/§f$total")
            }
        }

        onReceive<ClientboundAddEntityPacket> {
            if (pickedUpAt == 0L || type != EntityTypes.END_CRYSTAL || y.toInt() != 224) return@onReceive
            mc.execute {
                val player = mc.player ?: return@execute
                if (pickedUpAt == 0L || hypot(player.x - x, player.z - z) >= 5) return@execute
                val seconds = (System.currentTimeMillis() - pickedUpAt) / 1000f
                pickedUpAt = 0L
                best.time("Crystal", seconds, message = "§bCrystal §7placed in §6", sendMessage = placeTime)
            }
        }

        on<LevelEvent.Load> {
            pickedUpAt = 0L
            spawnTick = -1L
        }
    }

    private fun carrying(): Boolean = mc.player?.inventory?.getItem(8)?.hoverName?.string.equals("Energy Crystal", true)
}
