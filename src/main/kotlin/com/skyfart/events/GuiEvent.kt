/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.events

import com.skyfart.events.core.CancellableEvent
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot

abstract class GuiEvent(val screen: Screen) : CancellableEvent() {

    class Render(screen: Screen, val guiGraphics: GuiGraphicsExtractor, val mouseX: Int, val mouseY: Int) : GuiEvent(screen)

    class SlotClick(screen: Screen, val slotIndex: Int, val button: Int, val input: ContainerInput) : GuiEvent(screen) {
        /** The mouse button, or 0 for keys ([button] is then the hotbar slot). */
        val mouseButton: Int get() = if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) button else 0
    }

    class RenderSlot(screen: Screen, val guiGraphics: GuiGraphicsExtractor, val slot: Slot) : GuiEvent(screen) {
        val title: String = screen.title.string
    }

    class DrawTooltip(screen: Screen, val guiGraphics: GuiGraphicsExtractor, val mouseX: Int, val mouseY: Int) : GuiEvent(screen) {
        val title: String = screen.title.string
    }
}
