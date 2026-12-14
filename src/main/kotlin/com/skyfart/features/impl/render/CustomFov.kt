package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Sets the field of view to any value from 30 to 170, beyond vanilla's 110, and can turn off the FOV changes from
 * sprinting, speed and bows. Dying and being under water still change it as in vanilla (`CameraMixin`).
 */
object CustomFov : Module(
    name = "Custom FOV",
    category = Category.RENDER,
    description = "Field of view from 30 to 170, with optional dynamic FOV.",
) {
    private const val MAX_RESULT = 175f

    private val fov by NumberSetting("FOV", 110, 30..170, desc = "Field of view in degrees.")
    private val dynamicFov by BooleanSetting("Dynamic FOV", true, desc = "Keeps the FOV changes from sprinting, speed and bows. Off keeps the FOV fixed.")

    /** Last FOV the camera used while the module was on, for the self-test. */
    var lastFov = 0f
        private set

    /** The base FOV: replaces the video setting. */
    @JvmStatic
    fun baseFov(vanilla: Int): Int = if (enabled) fov else vanilla

    /** The movement FOV multiplier: 1 when dynamic FOV is off. */
    @JvmStatic
    fun fovModifier(vanilla: Float): Float = if (enabled && !dynamicFov) 1f else vanilla

    /** The final FOV, kept below 180 degrees where the projection breaks. */
    @JvmStatic
    fun result(fov: Float): Float {
        if (!enabled) return fov
        return fov.coerceAtMost(MAX_RESULT).also { lastFov = it }
    }
}
