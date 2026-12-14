package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.renderer.state.LightmapRenderState
import org.joml.Vector3f

/**
 * Lights up dark places by raising the lightmap's ambient light to a floor and the gamma to its maximum, without a
 * night vision effect or its icon (`LightmapMixin`).
 */
object Fullbright : Module(
    name = "Fullbright",
    category = Category.RENDER,
    description = "Full visibility in the dark, without a night vision effect.",
) {
    private val brightness by NumberSetting("Brightness", 1.0f, 0.1..1.0, 0.05, desc = "Lowest light level anything is drawn at; 1 is fully lit.")

    /** Lightmap updates changed, for the self-test. */
    var appliedFrames = 0
        private set

    @JvmStatic
    fun apply(state: LightmapRenderState): LightmapRenderState {
        if (!enabled) return state
        appliedFrames++
        val floor = brightness
        val ambient = state.ambientColor
        if (ambient.x() < floor || ambient.y() < floor || ambient.z() < floor) {
            state.ambientColor = Vector3f(maxOf(ambient.x(), floor), maxOf(ambient.y(), floor), maxOf(ambient.z(), floor))
        }
        state.brightness = 1f
        return state
    }
}
