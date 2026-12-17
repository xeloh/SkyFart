package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.dev.SelfTest
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
//? if >=26.3 {
import org.lwjgl.sdl.SDLMouse
//?} else {
/*import org.lwjgl.glfw.GLFW
*///?}

/**
 * When a server swaps one menu for another, the mouse is briefly grabbed and released, which recentres the cursor.
 * Shortly after a menu was open, the release puts the cursor back where it was (hook: `MouseHandlerMixin`).
 *
 * Hypixel's `/storage` closes the screen for a tick or two before opening an Ender Chest or Backpack page, so a
 * container that opens within [graceWindow] of the last container closing also keeps the cursor.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); the grace window is SkyFart's.
 */
object NoCursorReset : Module(
    name = "No Cursor Reset",
    category = Category.INVENTORY,
    description = "Keeps the cursor where it was when one menu opens right after another.",
) {
    private val unhookTimeout by NumberSetting("Unhook Timeout", 150, 0..1000, 10, desc = "How long after any menu was open the cursor position is kept.", unit = "ms")
    private val graceWindow by NumberSetting("Grace Window", 250, 0..1000, 10, desc = "How long after a container closes a newly opened container still keeps the cursor.", unit = "ms")
    private val allContainers by BooleanSetting("All Containers", false, desc = "Also applies to every other container screen, not only chest menus.")

    private var clock = System.currentTimeMillis()
    private var wasOpen = false

    /** When an [AbstractContainerScreen] was last closed (or replaced). */
    private var lastContainerClose = 0L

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
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen is AbstractContainerScreen<*>) {
                ScreenEvents.remove(screen).register { lastContainerClose = System.currentTimeMillis() }
            }
        }
    }

    /** Last position the OS cursor was moved to, for the self-test. */
    var lastWarp: Pair<Double, Double>? = null
        private set

    /** Moves the visible OS cursor to window position [x], [y] (the same units as `MouseHandler.xpos`). */
    @JvmStatic
    fun warpOsCursor(x: Double, y: Double) {
        lastWarp = x to y
        if (SelfTest.enabled) return
        val handle = mc.window.handle()
        //? if >=26.3 {
        SDLMouse.SDL_WarpMouseInWindow(handle, x.toFloat(), y.toFloat())
        //?} else {
        /*GLFW.glfwSetCursorPos(handle, x, y)
        *///?}
    }

    @JvmStatic
    fun shouldRestoreCursor(): Boolean {
        if (!enabled) return false
        val screen = mc.gui.screen()
        if (!(if (allContainers) screen is AbstractContainerScreen<*> else screen is ContainerScreen)) return false
        val now = System.currentTimeMillis()
        return now - clock < unhookTimeout || now - lastContainerClose <= graceWindow
    }
}
