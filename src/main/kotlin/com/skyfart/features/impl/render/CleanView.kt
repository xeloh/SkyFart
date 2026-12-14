package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.particle.Particle
import net.minecraft.client.particle.TerrainParticle
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes

/**
 * A clearer view: no block-breaking crumbs, and no potion swirls around you (or around everyone). Hooks:
 * `ParticleEngineMixin`, `ClientLevelMixin`. Written for SkyFart.
 */
object CleanView : Module(
    name = "Clean View",
    category = Category.RENDER,
    description = "Hides block-breaking particles and potion swirls.",
) {
    private val breaking by BooleanSetting("Hide Breaking Particles", true, desc = "Hides the block crumbs when blocks are mined or broken (and block dust from landing and sprinting).")
    private val ownSwirls by BooleanSetting("Hide Own Potion Swirls", true, desc = "Hides the potion effect swirls around you, which cover the camera.")
    private val allSwirls by BooleanSetting("Hide All Potion Swirls", false, desc = "Hides potion effect swirls around everyone.")

    @JvmStatic
    fun hideParticle(particle: Particle): Boolean = enabled && breaking && particle is TerrainParticle

    @JvmStatic
    fun hideParticle(options: ParticleOptions, x: Double, y: Double, z: Double): Boolean {
        if (!enabled || options.type != ParticleTypes.ENTITY_EFFECT) return false
        if (allSwirls) return true
        if (!ownSwirls) return false
        return mc.player?.boundingBox?.inflate(0.6)?.contains(x, y, z) == true
    }
}
