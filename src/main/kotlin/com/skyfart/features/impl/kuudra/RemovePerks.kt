/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.events.GuiEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.DenySound
import com.skyfart.utils.containsOneOf
import com.skyfart.utils.equalsOneOf
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

object RemovePerks : Module(
    name = "Remove Perks",
    category = Category.KUUDRA,
    description = "Dims or hides the perks you never buy in the Perk Menu and can ignore clicks on them, so nothing is sent."
) {
    override val legacySettings get() = mapOf("Remove For Non-Stunner" to "Remove For DPS")

    private val role by SelectorSetting("Role", Role.DPS, desc = "Stunner keeps Human Cannonball, DPS removes it too.")
    private val hide by BooleanSetting("Hide Completely", false, desc = "Leaves removed perks out instead of dimming them.")
    private val stunnerMode by BooleanSetting("Remove For Stunner", true, desc = "Remove perks while the role is Stunner.")
    private val dpsMode by BooleanSetting("Remove For DPS", true, desc = "Remove perks while the role is DPS.")

    private val customPerks by StringSetting("Custom Perks", "", 128, desc = "More perks to remove for both roles, by name or part of it, separated by commas.", placeholder = "Perk, Perk")
    private val preventMisclick by BooleanSetting("Prevent Misclick", true, desc = "Ignores clicks on removed perks. Nothing is sent for them.")
    private val denySound by BooleanSetting("Deny Sound", true, desc = "A quiet note when a click is stopped. Only you hear it.").withDependency { preventMisclick }

    enum class Role(private val label: String) {
        STUNNER("Stunner"), DPS("DPS");
        override fun toString() = label
    }

    /** Whether you are set up as the stunner, also used by Build Helper's "Go to stun" alert. */
    val isStunner get() = role == Role.STUNNER

    init {
        on<GuiEvent.RenderSlot> {
            if (title != "Perk Menu" || !slotCheck(slot.item.hoverName.string)) return@on
            if (!hide) {
                guiGraphics.item(slot.item, slot.x, slot.y)
                guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, DIM)
            }
            cancel()
        }

        on<GuiEvent.SlotClick> {
            if (!preventMisclick) return@on
            val container = screen as? AbstractContainerScreen<*> ?: return@on
            if (container.title.string != "Perk Menu") return@on
            // Cancelled before Minecraft handles the click, so no packet is ever made for it.
            if (!slotCheck(container.menu.slots.getOrNull(slotIndex)?.item?.hoverName?.string ?: return@on)) return@on
            cancel()
            if (denySound) DenySound.play()
        }
    }

    /** Shorter text would match nearly every item. */
    private const val MIN_CUSTOM = 3

    private const val DIM = 0xC0181818.toInt()

    private fun slotCheck(slot: String): Boolean =
        (if (isStunner) stunnerMode else dpsMode) && isRemoved(slot)

    private fun isRemoved(slot: String): Boolean =
        slot.containsOneOf("Steady Hands", "Bomberman", "Mining Frenzy") ||
        slot.equalsOneOf("Elle's Lava Rod", "Elle's Pickaxe", "Auto Revive") ||
        (!isStunner && slot.containsOneOf("Human Cannonball")) ||
        customPerks.split(',').any { it.trim().length >= MIN_CUSTOM && slot.contains(it.trim(), ignoreCase = true) }
}
