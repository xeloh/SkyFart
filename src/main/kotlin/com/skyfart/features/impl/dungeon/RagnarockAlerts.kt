/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.alert
import com.skyfart.utils.itemId
import com.skyfart.utils.modMessage
import com.skyfart.utils.strength
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.sounds.SoundEvents

object RagnarockAlerts : Module(
    name = "Ragnarock Alerts",
    category = Category.DUNGEONS,
    description = "Alerts when your Ragnarock is cast or cancelled, with the strength you gained. Works everywhere."
) {
    private val castAlert by BooleanSetting("Cast Alert", true, desc = "Alerts when you cast Ragnarock.")
    private val cancelAlert by BooleanSetting("Cancel Alert", true, desc = "Alerts when Ragnarock is cancelled.")
    private val strengthGained by BooleanSetting("Strength Gained", true, desc = "Tells you (only you) how much strength it gave.")

    private val cancelRegex = Regex("Ragnarock was cancelled due to (?:being hit|taking damage)!")

    init {
        on<MessageEvent.Chat> {
            if (cancelAlert && message.matches(cancelRegex)) alert("§cRagnarock Cancelled!")
        }

        onReceive<ClientboundSoundPacket> {
            if (!isCast(this)) return@onReceive
            mc.execute {
                if (castAlert) alert("§aCasted Rag")
                val gained = ((mc.player?.mainHandItem?.strength ?: return@execute) * 1.5).toInt()
                if (strengthGained) modMessage("§7Gained strength: §4$gained")
            }
        }
    }

    /** The sound the Ragnarock Axe makes when its cast finishes: a wolf's death at a pitch of its own. */
    fun isCast(packet: ClientboundSoundPacket): Boolean =
        packet.pitch == 1.4920635f && mc.player?.mainHandItem?.itemId == "RAGNAROCK_AXE" &&
            SoundEvents.WOLF_SOUNDS.entries.any { it.value.adultSounds.deathSound.value().location == packet.sound.value().location }
}
