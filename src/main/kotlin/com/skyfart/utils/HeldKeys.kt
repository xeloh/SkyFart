package com.skyfart.utils

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc

/** Keys and mouse buttons held down outside of screens, from vanilla's key mapping updates (`KeyMappingMixin`). */
object HeldKeys {
    private val held = HashSet<InputConstants.Key>()

    /** True when the last press was of a key already held: the system repeats those, they are not presses. */
    var repeated = false
        private set

    @JvmStatic
    fun set(key: InputConstants.Key, down: Boolean) {
        if (down) repeated = !held.add(key) else held -= key
    }

    /** Vanilla let go of every key (a screen opened); a release during it may never be reported. */
    @JvmStatic
    fun clear() = held.clear()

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
