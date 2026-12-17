package com.skyfart.features.impl.inventory

import com.skyfart.utils.render.keepPose
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.mixin.AbstractContainerScreenAccessor
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot

/**
 * Shared container plumbing for the inventory modules: routes key presses, mouse clicks, slot clicks and slot
 * overlays of every container screen to the modules that use them.
 */
object ContainerHooks {

    fun init() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            // The Inventory Buttons edit mode is an inventory too, but nothing can be done with the items there.
            if (screen !is AbstractContainerScreen<*> || screen is InventoryButtonsScreen) return@register
            ScreenKeyboardEvents.allowKeyPress(screen).register { _, event -> !onKey(screen, InputConstants.getKey(event)) }
            ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
                !InventoryButtons.onClick(screen, event) && !onKey(screen, InputConstants.Type.MOUSE.getOrCreate(event.button()), event)
            }
            ScreenMouseEvents.allowMouseRelease(screen).register { _, event -> !InventoryButtons.onRelease(event) }
        }
    }

    /** Returns true if a module used the key, which then does not reach the screen. */
    private fun onKey(screen: AbstractContainerScreen<*>, key: InputConstants.Key, mouseEvent: MouseButtonEvent? = null): Boolean {
        if (key == InputConstants.UNKNOWN) return false
        return WardrobeKeybinds.onKey(screen, key) ||
            ProtectItem.onKey(screen, key) ||
            SlotBinding.onKey(screen, key, mouseEvent)
    }

    @JvmStatic
    fun onSlotClicked(screen: AbstractContainerScreen<*>, slot: Slot?, slotId: Int, button: Int, input: ContainerInput): Boolean =
        SlotBinding.shouldBlockClick(screen, slot, button, input) ||
            ProtectItem.shouldBlockClick(screen, slot, slotId, button, input)

    @JvmStatic
    fun afterContents(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (StorageOverlay.isShown(screen)) return
        graphics.nextStratum()
        InventoryButtons.draw(screen, graphics, mouseX, mouseY)
        // extractContents ends with the pose back at the screen origin; slots are relative to the container.
        val accessor = screen as AbstractContainerScreenAccessor
        graphics.keepPose {
            graphics.pose().translate(accessor.skyfartLeftPos.toFloat(), accessor.skyfartTopPos.toFloat())
            SlotBinding.drawLocks(screen, graphics)
            SlotBinding.draw(screen, graphics, mouseX - accessor.skyfartLeftPos, mouseY - accessor.skyfartTopPos)
        }
        if (screen is ContainerScreen) ContainerValue.draw(screen, graphics)
    }

    // --- helpers

    val AbstractContainerScreen<*>.hovered: Slot? get() = (this as AbstractContainerScreenAccessor).skyfartHoveredSlot

    /** The screen title without formatting. */
    val AbstractContainerScreen<*>.plainTitle: String get() = title.string

    fun KeybindSetting.matches(key: InputConstants.Key): Boolean = value != InputConstants.UNKNOWN && value == key

    /** Clicks a slot of the open menu, the same packet a normal left click sends. */
    fun clickSlot(slotId: Int, button: Int = 0, input: ContainerInput = ContainerInput.PICKUP) {
        val player = mc.player ?: return
        mc.gameMode?.handleContainerInput(player.containerMenu.containerId, slotId, button, input, player)
    }
}
