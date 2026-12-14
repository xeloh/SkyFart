package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Sets the field of view to any value from 30 to 170, beyond vanilla's 110. Sprinting, speed and bows still change it
 * as set by vanilla's FOV Effects option, and dying and being under water as in vanilla (`CameraMixin`).
 */
object CustomFov : Module(
    name = "Custom FOV",
    category = Category.RENDER,
    description = "Field of view from 30 to 170, past vanilla's 110.",
) {
    private const val MAX_RESULT = 175f

    private val fov by NumberSetting("FOV", 110, 30..170, desc = "Field of view in degrees.")

    /** Last FOV the camera used while the module was on, for the self-test. */
    var lastFov = 0f
        private set

    /** The base FOV: replaces the video setting. */
    @JvmStatic
    fun baseFov(vanilla: Int): Int = if (enabled) fov else vanilla

    /** The final FOV, kept below 180 degrees where the projection breaks. */
    @JvmStatic
    fun result(fov: Float): Float {
        if (!enabled) return fov
        return fov.coerceAtMost(MAX_RESULT).also { lastFov = it }
    }
}
