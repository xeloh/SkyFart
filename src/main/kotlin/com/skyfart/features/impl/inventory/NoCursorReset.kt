package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen

/**
 * When a server swaps one menu straight for another, the mouse is briefly grabbed and released, which recentres the
 * cursor. Shortly after a menu was open, the release puts the cursor back where it was (hook: `MouseHandlerMixin`).
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
object NoCursorReset : Module(
    name = "No Cursor Reset",
    category = Category.INVENTORY,
    description = "Keeps the cursor where it was when one menu opens right after another.",
) {
    private val unhookTimeout by NumberSetting("Unhook Timeout", 150, 0..1000, 10, desc = "How long after a menu was open the cursor position is kept.", unit = "ms")
    private val allContainers by BooleanSetting("All Containers", false, desc = "Also applies to every other container screen, not only chest menus.")

    private var clock = System.currentTimeMillis()
    private var wasOpen = false

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (mc.gui.screen() != null) {
                wasOpen = true
                clock = System.currentTimeMillis()
            } else if (wasOpen) {
                wasOpen = false
                clock = System.currentTimeMillis()
            }
        }
    }

    @JvmStatic
    fun shouldRestoreCursor(): Boolean {
        if (!enabled || System.currentTimeMillis() - clock >= unhookTimeout) return false
        val screen = mc.gui.screen()
        return if (allContainers) screen is AbstractContainerScreen<*> else screen is ContainerScreen
    }
}
