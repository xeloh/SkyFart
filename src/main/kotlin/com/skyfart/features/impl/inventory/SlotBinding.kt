package com.skyfart.features.impl.inventory

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.inventory.ContainerHooks.hovered
import com.skyfart.features.impl.inventory.ContainerHooks.matches
import com.skyfart.utils.Color
import com.skyfart.utils.Keys
import com.skyfart.utils.SuccessSound
import com.skyfart.SkyFart.mc
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.drawLine
import com.skyfart.utils.render.hollowFill
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import java.io.File
import java.util.TreeMap
import java.util.TreeSet

/**
 * Binds inventory slots to hotbar slots in the player inventory. Shift + left click on either slot of a bind swaps
 * the two items with a single click.
 *
 * Press the Bind Key over one slot, then over the other, to bind them; press it over a bound slot to unbind.
 *
 * Slot Locking: the Lock Key over a slot of your inventory (in any menu) locks or unlocks it. A locked slot's item
 * cannot be picked up, moved, swapped (also with number keys) or dropped; it shows a small lock in its corner.
 * A locked slot that is also bound still swaps with its bound slot on Shift + click.
 *
 * Binds and locks are stored in `config/skyfart/slot_binds.json`.
 *
 * Bind and swap logic ported from Odin's SlotBinds (BSD-3-Clause, Copyright (c) 2025, odtheking), as also used by
 * LayBalt-QOL; drawing is SkyFart's own.
 */
object SlotBinding : Module(
    name = "Slot Binding",
    category = Category.INVENTORY,
    description = "Binds inventory slots to hotbar slots. Shift + click a bound slot to swap the two items.",
) {
    private val bindKey = +KeybindSetting("Bind Key", Keys.L, "Press over an inventory slot and then over a hotbar slot to bind them; over a bound slot to unbind.")
    private val hoverOnly by BooleanSetting("Hover Only", false, desc = "Only shows a bind while one of its slots is hovered.")
    private val drawLines by BooleanSetting("Connector Lines", true, desc = "Draws a line between bound slots.")
    private val feedback by BooleanSetting("Chat Feedback", true, desc = "Prints a message when a bind or lock is added or removed.")
    private val lockKey = +KeybindSetting("Lock Key", Keys.K, "Press over a slot of your inventory to lock or unlock it. Locked slots cannot be picked up, moved, swapped or dropped.")
    private val lockIcon by BooleanSetting("Lock Icon", true, desc = "Shows a small lock in the corner of locked slots.")
    private val bindSound by BooleanSetting("Bind Sound", true, desc = "Plays the Etherwarp sound when two slots are bound.")
    private val lockSound by BooleanSetting("Lock Sound", true, desc = "Plays the Etherwarp sound when a slot is locked or unlocked.")

    private val file = File(SkyFart.configDir, "slot_binds.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Inventory slot (9-35) to hotbar slot (36-44), as menu slot ids of the player inventory. */
    val binds: TreeMap<Int, Int> = TreeMap()

    /** Locked slots, as player inventory indices: 0-8 hotbar, 9-35 main inventory, 36-39 armor, 40 offhand. */
    val locked: TreeSet<Int> = TreeSet()

    private var pending: Int? = null
    private var pendingScreen: AbstractContainerScreen<*>? = null

    private val lineColor = Color(235, 235, 235, 0.85f)
    private val borderColor = Color(170, 170, 170, 0.9f)
    private val activeColor = Color(255, 255, 255, 1f)

    init {
        load()
    }

    private fun isHotbar(slot: Int) = slot in 36..44
    private fun isBindable(slot: Int) = slot in 9..44

    fun onKey(screen: AbstractContainerScreen<*>, key: InputConstants.Key, mouse: MouseButtonEvent?): Boolean {
        if (!enabled) return false
        if (lockKey.matches(key)) {
            val hovered = screen.hovered?.takeIf { it.container is Inventory } ?: return false
            toggleLock(hovered.containerSlot)
            return true
        }
        if (screen !is InventoryScreen) return false
        if (pendingScreen !== screen) pending = null
        val slot = screen.hovered?.index ?: return false

        if (bindKey.matches(key)) {
            if (!isBindable(slot)) return false
            pendingScreen = screen
            bind(slot)
            return true
        }

        if (mouse == null || mouse.button() != InputConstants.MOUSE_BUTTON_LEFT || !mouse.hasShiftDown()) return false
        val partner = binds[slot] ?: binds.entries.firstOrNull { it.value == slot }?.key ?: return false
        val inventorySlot = if (isHotbar(slot)) partner else slot
        val hotbarSlot = if (isHotbar(slot)) slot else partner
        // Locked slots still swap with their bound slot: this click goes straight to the game mode and not through
        // slotClicked, where Slot Locking blocks every other click.
        ContainerHooks.clickSlot(inventorySlot, hotbarSlot - 36, ContainerInput.SWAP)
        return true
    }

    private fun bind(slot: Int) {
        val first = pending
        if (first == null) {
            when {
                slot in binds -> {
                    val hotbar = binds.remove(slot)!!
                    save()
                    message("§7Removed the bind of slot §f$slot§7 to hotbar §f${hotbar - 35}§7.")
                }
                binds.containsValue(slot) -> {
                    binds.entries.removeIf { it.value == slot }
                    save()
                    message("§7Removed every bind to hotbar §f${slot - 35}§7.")
                }
                else -> pending = slot
            }
            return
        }
        pending = null
        if (first == slot) return
        if (isHotbar(first) == isHotbar(slot)) return message("§7Bind one inventory slot to one hotbar slot.")
        val inventorySlot = if (isHotbar(first)) slot else first
        val hotbarSlot = if (isHotbar(first)) first else slot
        binds[inventorySlot] = hotbarSlot
        save()
        message("§fBound slot $inventorySlot to hotbar ${hotbarSlot - 35}.")
        if (bindSound) SuccessSound.play()
    }

    private fun message(text: String) {
        if (feedback) modMessage(text)
    }

    /** Draws binds and the bind in progress. The pose and the mouse are relative to the container. */
    fun draw(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (!enabled || screen !is InventoryScreen) return
        val slots = screen.menu.slots
        val hovered = screen.hovered?.index
        for ((inventorySlot, hotbarSlot) in binds) {
            if (hoverOnly && hovered != inventorySlot && hovered != hotbarSlot) continue
            val a = slots.getOrNull(inventorySlot) ?: continue
            val b = slots.getOrNull(hotbarSlot) ?: continue
            val highlight = hovered == inventorySlot || hovered == hotbarSlot
            if (drawLines) {
                graphics.drawLine(a.x + 8f, a.y + 8f, b.x + 8f, b.y + 8f, if (highlight) activeColor else lineColor, 0.5f)
            }
            val border = if (highlight) activeColor else borderColor
            graphics.hollowFill(a.x, a.y, 16, 16, 1, border)
            graphics.hollowFill(b.x, b.y, 16, 16, 1, border)
        }
        val first = pending?.takeIf { pendingScreen === screen }?.let(slots::getOrNull) ?: return
        graphics.hollowFill(first.x, first.y, 16, 16, 1, activeColor)
        graphics.drawLine(first.x + 8f, first.y + 8f, mouseX.toFloat(), mouseY.toFloat(), activeColor, 0.5f)
    }

    // --- slot locking

    /** Locks or unlocks player inventory slot [index]. */
    fun toggleLock(index: Int) {
        if (!locked.remove(index)) {
            locked.add(index)
            message("§fLocked slot ${slotName(index)}.")
        } else {
            message("§7Unlocked slot §f${slotName(index)}§7.")
        }
        if (lockSound) SuccessSound.play()
        save()
    }

    private fun slotName(index: Int): String = when (index) {
        in 0..8 -> "hotbar ${index + 1}"
        in 36..39 -> "armor ${40 - index}"
        40 -> "offhand"
        else -> "$index"
    }

    /** True if [slot] is a locked slot of the player inventory. */
    fun isLocked(slot: Slot?): Boolean = enabled && slot != null && slot.container is Inventory && slot.containerSlot in locked

    /** True if hotbar slot [hotbar] (0-8, or 40 for the offhand) is locked. */
    private fun isLockedIndex(index: Int): Boolean = enabled && index in locked

    /**
     * True if a click would move an item out of or into a locked slot: any click on the slot itself, a number-key or
     * offhand swap that involves a locked hotbar slot, and a double click that would gather from a locked slot.
     */
    fun shouldBlockClick(screen: AbstractContainerScreen<*>, slot: Slot?, button: Int, input: ContainerInput): Boolean {
        if (!enabled || locked.isEmpty()) return false
        if (input == ContainerInput.CLONE) return false
        if (isLocked(slot)) return true
        if (input == ContainerInput.SWAP && isLockedIndex(button)) return true
        if (input == ContainerInput.PICKUP_ALL) {
            val carried = screen.menu.carried
            if (!carried.isEmpty && screen.menu.slots.any { isLocked(it) && ItemStack.isSameItemSameComponents(it.item, carried) }) return true
        }
        return false
    }

    /** The drop key outside of menus: blocked while the selected hotbar slot is locked. */
    @JvmStatic
    fun blockHeldDrop(): Boolean = mc.player?.let { isLockedIndex(it.inventory.selectedSlot) } ?: false

    /** The swap-offhand key outside of menus: blocked while the selected hotbar slot or the offhand is locked. */
    @JvmStatic
    fun blockOffhandSwap(): Boolean = blockHeldDrop() || isLockedIndex(Inventory.SLOT_OFFHAND)

    /** Draws a small padlock in the top-right corner of a slot at [x], [y]. */
    fun drawLock(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        if (!lockIcon) return
        val left = x + 11
        val top = y
        // Shackle: 3 wide, 2 tall, white outline.
        graphics.fill(left + 1, top, left + 4, top + 1, LOCK_LIGHT)
        graphics.fill(left + 1, top + 1, left + 2, top + 3, LOCK_LIGHT)
        graphics.fill(left + 3, top + 1, left + 4, top + 3, LOCK_LIGHT)
        // Body: dark fill with a white border and a keyhole.
        graphics.fill(left, top + 2, left + 5, top + 6, LOCK_LIGHT)
        graphics.fill(left + 1, top + 3, left + 4, top + 5, LOCK_DARK)
        graphics.fill(left + 2, top + 3, left + 3, top + 4, LOCK_LIGHT)
    }

    /** Draws the padlock on every locked slot of [screen]; the pose is relative to the container. */
    fun drawLocks(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor) {
        if (!enabled || !lockIcon || locked.isEmpty()) return
        for (slot in screen.menu.slots) if (slot.isActive && isLocked(slot)) drawLock(graphics, slot.x, slot.y)
    }

    private const val LOCK_LIGHT = 0xE6F0F0F0.toInt()
    private const val LOCK_DARK = 0xFF1A1A1A.toInt()

    // --- storage

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            // Older files are a flat object of binds.
            val bindJson = json.getAsJsonObject("binds") ?: json.takeUnless { it.has("locked") } ?: JsonObject()
            for ((key, value) in bindJson.entrySet()) {
                val inventorySlot = key.toIntOrNull() ?: continue
                val hotbarSlot = value.takeIf { it.isJsonPrimitive }?.asInt ?: continue
                if (inventorySlot in 9..35 && isHotbar(hotbarSlot)) binds[inventorySlot] = hotbarSlot
            }
            json.getAsJsonArray("locked")?.forEach { element ->
                element.asInt.takeIf { it in 0..40 }?.let(locked::add)
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            json.add("binds", JsonObject().apply { binds.forEach { (k, v) -> addProperty(k.toString(), v) } })
            json.add("locked", JsonArray().apply { locked.forEach(::add) })
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
