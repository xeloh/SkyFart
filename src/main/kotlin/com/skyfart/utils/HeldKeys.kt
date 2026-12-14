package com.skyfart.utils

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc

/** Keys and mouse buttons held down outside of screens, from vanilla's key mapping updates (`KeyMappingMixin`). */
object HeldKeys {
    private val held = HashSet<InputConstants.Key>()

    @JvmStatic
    fun set(key: InputConstants.Key, down: Boolean) {
        if (down) held += key else held -= key
    }

    /** Whether [key] is held while no screen is open. */
    fun isDown(key: InputConstants.Key): Boolean {
        // Keys released while a screen is open never reach set(false).
        if (mc.gui.screen() != null) {
            held.clear()
            return false
        }
        return key != InputConstants.UNKNOWN && key in held
    }
}
