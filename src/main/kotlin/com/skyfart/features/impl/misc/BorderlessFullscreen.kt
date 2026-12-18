package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents

/**
 * Part of [Tweaks]: fullscreen as a borderless window covering the monitor, so Alt-Tab and a second screen do not minimize the game.
 *
 * On Minecraft 26.3 the game itself has a borderless mode (its Exclusive Fullscreen option turned off); this
 * keeps that mode on. On 26.2 fullscreen becomes an undecorated window at the monitor's position and size
 * (`WindowMixin`). Written for SkyFart; the idea comes from Patcher's borderless fullscreen (no code used).
 */
object BorderlessFullscreen {
    internal const val NAME = "Borderless Fullscreen"

    /** Registered on [Tweaks], which saves it. */
    internal val setting = BooleanSetting(NAME, false, desc = "Fullscreen as a borderless window, so Alt-Tab does not minimize the game. Works best with Video Settings → Exclusive Fullscreen: Off (borderless).")

    private var applied = false

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (active() != applied) {
                applied = active()
                apply()
            }
        }
    }

    /** Read by `WindowMixin` each time the window enters or leaves fullscreen. */
    @JvmStatic
    fun active(): Boolean = Tweaks.enabled && setting.value

    private fun apply() {
        //? if >=26.3 {
        mc.window.setExclusiveFullscreen(if (active()) false else mc.options.exclusiveFullscreen().get())
        //?} else {
        /*// WindowMixin adds the interface to the window.
        (mc.window as Any as com.skyfart.utils.BorderlessWindow).`skyfart$reapply`()
        *///?}
    }
}
