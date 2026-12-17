/*
 * The Mana Drain and danger block checks are ported from IQAddons (Apache-2.0) and the Dropship check from VolcAddons
 * (MIT, Copyright (c) 2023 Allen Zheng), see THIRD_PARTY_NOTICES.md. Changed: written in Kotlin for SkyFart, and
 * everything is shown to you only, nothing goes to party chat.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.dungeon.RagnarockAlerts
import com.skyfart.utils.alert
import com.skyfart.utils.itemId
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.world.entity.monster.Ghast
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.block.Blocks
import kotlin.math.hypot

object KuudraAlerts : Module(
    name = "Kuudra Alerts",
    category = Category.KUUDRA,
    description = "Alerts for dropships and tentacles, and reminders to use your Ragnarock Axe and to deal damage."
) {
    private val dropship by BooleanSetting("Dropship Alert", true, desc = "Title when a dropship gets close to the platform.")
    private val tentacle by BooleanSetting("Tentacle Alert", true, desc = "Title when the ground under you turns into a tentacle's danger zone.")
    private val ragnarock by BooleanSetting("Ragnarock Axe Reminder", true, desc = "Title to use your Ragnarock Axe when the last phase begins, if you have one and have not cast it yet.")
    private val ragnarockDelay by NumberSetting("Reminder Delay", 0f, 0.0..10.0, 0.5, desc = "How long after the phase begins.", unit = "s").withDependency { ragnarock }
    private val dps by BooleanSetting("DPS Reminder", true, desc = "Title when Kuudra can be damaged in the last phase.")

    // Last, as hardly anyone needs it anymore.
    private val manaDrain by BooleanSetting(MANA_DRAIN, false, desc = "DEPRECATED: the End Stone Sword was nerfed and its Extreme Focus only works in The End now, so this no longer triggers in Kuudra. Tells you how much mana it used and how many players were in range.")

    internal const val MANA_DRAIN = "Mana Drain (DEPRECATED)"

    private val manaRegex = Regex("^Used Extreme Focus! \\((\\d+) Mana\\)$")

    private val seenShips = HashSet<Int>()
    private var lastDanger = 0L
    private var lastPhase = 0
    private var remindAt = 0L
    @Volatile private var lastCast = 0L

    init {
        on<MessageEvent.Chat> {
            if (!manaDrain || !KuudraUtils.inKuudra) return@on
            val mana = manaRegex.find(message)?.groupValues?.get(1) ?: return@on
            val player = mc.player ?: return@on
            val near = mc.level?.players()?.count { it !== player && isRealPlayer(it) && it.distanceTo(player) <= 7 } ?: 0
            modMessage("§bMana Drain: §f$mana §7mana on §f$near §7player${if (near == 1) "" else "s"}")
        }

        onReceive<ClientboundSoundPacket> { if (RagnarockAlerts.isCast(this)) lastCast = System.currentTimeMillis() }

        on<TickEvent.End> {
            val player = mc.player
            if (!KuudraUtils.inKuudra || player == null) return@on
            val now = System.currentTimeMillis()

            if (KuudraUtils.phase != lastPhase) {
                lastPhase = KuudraUtils.phase
                if (lastPhase == 4) {
                    if (dps) alert("§c§lDPS!")
                    remindAt = now + (ragnarockDelay * 1000).toLong() + if (dps) 1_000 else 0
                }
            }
            if (remindAt != 0L && now >= remindAt) {
                remindAt = 0L
                val hasAxe = (0..8).any { player.inventory.getItem(it).itemId == "RAGNAROCK_AXE" }
                if (ragnarock && hasAxe && now - lastCast > 10_000) alert("§6§lUse Rag Axe!")
            }

            if (player.tickCount % 5 != 0) return@on
            if (dropship) for (entity in level.entitiesForRendering()) {
                if (entity is Ghast && hypot(entity.x + 101, entity.z + 105) in 10.0..20.0 && seenShips.add(entity.id)) alert("§c§lDropship!")
            }
            if (tentacle && now - lastDanger >= 1_000) dangerBelow(player)?.let {
                lastDanger = now
                alert(it)
            }
        }

        on<LevelEvent.Load> {
            seenShips.clear()
            lastPhase = 0
            remindAt = 0L
        }
    }

    private fun isRealPlayer(player: Player) = player.uuid.version() == 4

    /** Tentacles color the ground before they hit: green first, then yellow to red just before. */
    private fun dangerBelow(player: Player): String? {
        val level = mc.level ?: return null
        for (below in 0..4) {
            val block = level.getBlockState(player.blockPosition().below(below)).block
            if (warnBlocks.any { it == block }) return "§a§lDANGER"
            if (hitBlocks.any { it == block }) return "§c§lJUMP!"
        }
        return null
    }

    private val warnBlocks by lazy { listOf(DyeColor.GREEN, DyeColor.LIME).map { Blocks.DYED_TERRACOTTA.pick(it) } }
    private val hitBlocks by lazy { listOf(DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.RED).map { Blocks.DYED_TERRACOTTA.pick(it) } }
}
