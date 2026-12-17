/*
 * Counting runs and reading the count from Vesuvius' pages is ported from IQAddons (Apache-2.0, see
 * THIRD_PARTY_NOTICES.md). Changed: written in Kotlin for SkyFart; alerts are shown to you only.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.dev.DevTools
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.GuiEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.ScreenCloseEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.alert
import com.skyfart.utils.equalsOneOf
import com.skyfart.utils.loreString
import com.skyfart.utils.modMessage
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.item.Items

object ChestCap : Module(
    name = "60-Chest Cap Alert",
    category = Category.KUUDRA,
    description = "Counts your unopened Kuudra chests and warns 10, 5 and 1 run before the cap of 60, and on the last run."
) {
    private const val MAX = 60

    private val titleAlert by BooleanSetting("Title Alert", true, desc = "Also shows the warnings as a title with a sound.")
    private val hud by TextHUD("Chest Count HUD", "How many chests are waiting, in Kuudra.", example = { "§6Chests: §f42§7/60" }) {
        if (KuudraUtils.inKuudra) "§6Chests: ${if (MAX - chests <= 5) "§c" else "§f"}$chests§7/$MAX" else null
    }
    private var count: Int by NumberSetting<Int>("Unopened Chests", 0, 0..MAX, 1, desc = "How many chests you have. Set by itself when you look through all pages of Vesuvius.")

    /** The count while `/sf dev` pretends a run, so that yours stays right. */
    internal var testCount = 0
    private var chests: Int
        get() = if (DevTools.location == DevTools.Location.REAL) count else testCount
        set(value) {
            if (DevTools.location != DevTools.Location.REAL) testCount = value else {
                count = value
                config?.save()
            }
        }

    private val reset by ActionSetting("Reset Count", desc = "Starts counting from 0.") {
        count = 0
        config?.save()
        modMessage("Kuudra chest count reset.")
    }

    private const val RUN_START = "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!"
    private const val RUN_END = "[NPC] Elle: Good job everyone. A hard fought battle come to an end. Let's get out of here before we run into any more trouble!"

    private val rewardRegex = Regex("^(Free|Paid) Chest$")
    private val vesuviusRegex = Regex("^(?:\\((\\d+)/(\\d+)\\)\\s*)?(?:croesus|vesuvius)$", RegexOption.IGNORE_CASE)
    private val runSlots = listOf(10..16, 19..25, 28..34, 37..43).flatten()

    /** Runs per Vesuvius page seen since the menu was opened. */
    private val pages = HashMap<Int, Int>()
    private var lastContainer = -1
    private var ticks = 0

    init {
        on<MessageEvent.Chat> {
            if (!KuudraUtils.inKuudra) return@on
            if (message == RUN_START && chests == MAX - 1) warn("§6§lLast Run!", "This run brings you to the cap of §f$MAX§7 chests. Open them afterwards.")
            if (message == RUN_END) {
                set(chests + 1)
                when (val left = MAX - chests) {
                    10, 5 -> warn("§e§l$left Runs Left", "§f$left§7 runs until the cap of $MAX chests.")
                    1 -> warn("§6§l1 Run Left", "§f1§7 run until the cap of $MAX chests.")
                    0 -> warn("§c§lChest Cap Reached!", "You have §f$MAX§7 chests, the most Hypixel keeps. Open some at Vesuvius.")
                }
            }
        }

        on<GuiEvent.SlotClick> {
            if (!rewardRegex.matches(screen.title.string)) return@on
            val menu = (screen as? AbstractContainerScreen<*>)?.menu ?: return@on
            val item = menu.slots.getOrNull(slotIndex)?.item ?: return@on
            if (!item.`is`(Items.CHEST) || menu.containerId == lastContainer) return@on
            val lore = item.loreString
            if ("Click to open!" !in lore || lore.any { it.equalsOneOf("Already opened!", "Can't open another chest!") }) return@on
            lastContainer = menu.containerId
            set(chests - 1)
        }

        on<TickEvent.End> {
            if (ticks++ % 10 != 0) return@on
            val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return@on
            val match = vesuviusRegex.find(screen.title.string.noControlCodes.trim()) ?: return@on
            val items = runSlots.mapNotNull { screen.menu.slots.getOrNull(it)?.item }
            // The server fills the menu after opening it; nothing on the page yet means it is still loading.
            if (items.all { it.isEmpty }) return@on
            pages[match.groupValues[1].toIntOrNull() ?: 1] = items.count { item ->
                "Kuudra's Hollow" in item.hoverName.string && item.loreString.any { "Chests expire in" in it }
            }
            if (pages.size >= (match.groupValues[2].toIntOrNull() ?: 1)) set(pages.values.sum())
        }

        on<ScreenCloseEvent> {
            // Turning a page closes one menu and opens the next right away, so look again a moment later.
            com.skyfart.utils.handlers.schedule(10) {
                val title = mc.gui.screen()?.title?.string?.noControlCodes?.trim()
                if (title == null || !vesuviusRegex.matches(title)) pages.clear()
            }
        }
    }

    private fun set(new: Int) {
        val value = new.coerceIn(0, MAX)
        if (value != chests) chests = value
    }

    private fun warn(title: String, message: String) {
        modMessage("§7$message")
        if (titleAlert) alert(title)
    }
}
