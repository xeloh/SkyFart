package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents

/**
 * Fullscreen as a borderless window covering the monitor, so Alt-Tab and a second screen do not minimize the game.
 *
 * On Minecraft 26.3 the game itself has a borderless mode (its Exclusive Fullscreen option turned off); the module
 * keeps that mode on. On 26.2 fullscreen becomes an undecorated window at the monitor's position and size
 * (`WindowMixin`). Written for SkyFart; the idea comes from Patcher's borderless fullscreen (no code used).
 */
object BorderlessFullscreen : Module(
    name = "Borderless Fullscreen",
    category = Category.AUDIO_MISC,
    description = "Fullscreen as a borderless window, so Alt-Tab does not minimize the game. Works best with Video Settings → Exclusive Fullscreen: Off (borderless).",
) {
    private var applied = false

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (enabled != applied) {
                applied = enabled
                apply()
            }
        }
    }

    /** Read by `WindowMixin` each time the window enters or leaves fullscreen. */
    @JvmStatic
    fun active(): Boolean = enabled

    private fun apply() {
        //? if >=26.3 {
        mc.window.setExclusiveFullscreen(if (enabled) false else mc.options.exclusiveFullscreen().get())
        //?} else {
        /*// WindowMixin adds the interface to the window.
        (mc.window as Any as com.skyfart.utils.BorderlessWindow).`skyfart$reapply`()
        *///?}
    }
}
