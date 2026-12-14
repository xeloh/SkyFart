package com.skyfart.features.impl.inventory

import com.google.gson.GsonBuilder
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
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.drawLine
import com.skyfart.utils.render.hollowFill
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import java.io.File
import java.util.TreeMap

/**
 * Binds inventory slots to hotbar slots in the player inventory. Shift + left click on either slot of a bind swaps
 * the two items with a single click.
 *
 * Press the Bind Key over one slot, then over the other, to bind them; press it over a bound slot to unbind.
 * Stored in `config/skyfart/slot_binds.json`.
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
    private val feedback by BooleanSetting("Chat Feedback", true, desc = "Prints a message when a bind is added or removed.")

    private val file = File(SkyFart.configDir, "slot_binds.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Inventory slot (9-35) to hotbar slot (36-44), as menu slot ids of the player inventory. */
    val binds: TreeMap<Int, Int> = TreeMap()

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
        if (!enabled || screen !is InventoryScreen) return false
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

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            for ((key, value) in json.entrySet()) {
                val inventorySlot = key.toIntOrNull() ?: continue
                val hotbarSlot = value.asInt
                if (inventorySlot in 9..35 && isHotbar(hotbarSlot)) binds[inventorySlot] = hotbarSlot
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            binds.forEach { (k, v) -> json.addProperty(k.toString(), v) }
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
