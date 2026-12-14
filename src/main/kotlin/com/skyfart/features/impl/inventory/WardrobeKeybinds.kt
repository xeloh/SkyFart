package com.skyfart.features.impl.inventory

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.DropdownSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.inventory.ContainerHooks.matches
import com.skyfart.features.impl.inventory.ContainerHooks.plainTitle
import com.skyfart.utils.Keys
import com.skyfart.utils.modMessage
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

/**
 * Keybinds for the Wardrobe and the Equipment Loadout menus. They only act while that menu is already open on
 * screen, and each key press is exactly one click in it: a slot, or the page arrow when the slot is on another page.
 * Nothing is opened or clicked in the background.
 *
 * Menu titles and slot layouts ported from Odin's WardrobeKeybinds and LoadoutKeybinds
 * (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
object WardrobeKeybinds : Module(
    name = "Wardrobe Keybinds",
    category = Category.INVENTORY,
    description = "Keybinds for Wardrobe slots 1-18 and Equipment Loadouts, active only while that menu is open.",
) {
    private val nextPage = +KeybindSetting("Next Page", Keys.RIGHT, "Goes to the next page of the Wardrobe or Loadout menu.")
    private val previousPage = +KeybindSetting("Previous Page", Keys.LEFT, "Goes to the previous page of the Wardrobe or Loadout menu.")
    private val unequip = +KeybindSetting("Unequip", InputConstants.UNKNOWN, "Unequips the equipped Wardrobe set.")
    private val preventUnequip by BooleanSetting("Prevent Unequip", false, desc = "A slot key does nothing if that set is already equipped.")

    private val showWardrobe by DropdownSetting("Wardrobe Slots", false, desc = "Keybinds for Wardrobe slots 1-18.")
    private val wardrobeKeys = (1..18).map { n ->
        +KeybindSetting("Wardrobe $n", if (n <= 9) Keys.KEYBOARD.getOrCreate(Keys.digit(n)) else InputConstants.UNKNOWN, "Equips Wardrobe slot $n (page ${(n - 1) / 9 + 1}).")
            .withDependency { showWardrobe }
    }

    private val showLoadout by DropdownSetting("Loadout Slots", false, desc = "Keybinds for Equipment Loadout slots 1-12.")
    private val loadoutDefaults = intArrayOf(
        Keys.digit(1), Keys.digit(2), Keys.digit(3), Keys.digit(4), Keys.digit(5), Keys.digit(6),
        Keys.digit(7), Keys.digit(8), Keys.digit(9), Keys.digit(0), Keys.MINUS, Keys.EQUALS,
    )
    private val loadoutKeys = (1..12).map { n ->
        +KeybindSetting("Loadout $n", loadoutDefaults[n - 1], "Equips Loadout slot $n.")
            .withDependency { showLoadout }
    }

    private val wardrobeTitle = Regex("""^\((\d+)/(\d+)\) (?:Armor|Equipment) Sets$""")
    private val loadoutTitle = Regex("""^\((\d+)/(\d+)\) Loadout""")
    private val equippedName = Regex("""Slot (\d+): Equipped""")

    /** Wardrobe: first set slot of a page, page arrows. */
    private const val WARDROBE_FIRST = 36
    private const val WARDROBE_NEXT = 53
    private const val WARDROBE_PREVIOUS = 45

    /** Loadout: set slots of a page in order, page arrows. */
    private val LOADOUT_SLOTS = intArrayOf(14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43)
    private const val LOADOUT_NEXT = 44
    private const val LOADOUT_PREVIOUS = 17

    private var lastClick = 0L

    /** Slot id the last key press clicked, for the self-test. */
    var lastClickedSlot = -1
        private set

    fun onKey(screen: AbstractContainerScreen<*>, key: InputConstants.Key): Boolean {
        if (!enabled) return false
        val title = screen.plainTitle
        wardrobeTitle.find(title)?.let { return onWardrobe(screen, key, it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        loadoutTitle.find(title)?.let { return onLoadout(key, it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        return false
    }

    private fun onWardrobe(screen: AbstractContainerScreen<*>, key: InputConstants.Key, page: Int, pages: Int): Boolean {
        val slots = screen.menu.slots
        val equipped = slots.firstOrNull { equippedName.matches(it.item.hoverName.string) }?.index
        val target = when {
            nextPage.matches(key) -> if (page < pages) WARDROBE_NEXT else return true
            previousPage.matches(key) -> if (page > 1) WARDROBE_PREVIOUS else return true
            unequip.matches(key) -> equipped ?: return true
            else -> {
                val n = wardrobeKeys.indexOfFirst { it.matches(key) }.takeIf { it >= 0 } ?: return false
                val setPage = n / 9 + 1
                when {
                    setPage > pages -> return true
                    setPage > page -> WARDROBE_NEXT
                    setPage < page -> WARDROBE_PREVIOUS
                    else -> {
                        val slot = WARDROBE_FIRST + n % 9
                        if (slot == equipped && preventUnequip) {
                            modMessage("§7That set is already equipped.")
                            return true
                        }
                        if (slots.getOrNull(slot)?.item?.isEmpty != false) return true
                        slot
                    }
                }
            }
        }
        click(target)
        return true
    }

    private fun onLoadout(key: InputConstants.Key, page: Int, pages: Int): Boolean {
        val target = when {
            nextPage.matches(key) -> if (page < pages) LOADOUT_NEXT else return true
            previousPage.matches(key) -> if (page > 1) LOADOUT_PREVIOUS else return true
            else -> LOADOUT_SLOTS[loadoutKeys.indexOfFirst { it.matches(key) }.takeIf { it >= 0 } ?: return false]
        }
        click(target)
        return true
    }

    /** One click per key press; held-key repeats are ignored. */
    private fun click(slot: Int) {
        val now = System.currentTimeMillis()
        if (now - lastClick < 250) return
        lastClick = now
        lastClickedSlot = slot
        ContainerHooks.clickSlot(slot)
    }
}
