package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LightningBolt

/**
 * Hides large explosion particles (the big puffs of TNT, creepers and many SkyBlock abilities) and lightning bolts.
 * Only drawing is affected. Hooks: `ClientLevelMixin`, `EntityRenderDispatcherMixin`.
 */
object HideWorldEffects : Module(
    name = "Hide World Effects",
    category = Category.RENDER,
    description = "Hides large explosion particles and lightning bolts.",
) {
    private val hideExplosions by BooleanSetting("Hide Large Explosions", true, desc = "Hides the large explosion particles.")
    private val hideLightning by BooleanSetting("Hide Lightning", true, desc = "Hides lightning bolts.")

    /** Particles and bolts skipped, for the self-test. */
    var hiddenExplosions = 0
        private set
    var hiddenLightning = 0
        private set

    @JvmStatic
    fun hideParticle(particle: ParticleOptions): Boolean {
        if (!enabled || !hideExplosions) return false
        val type = particle.type
        val hide = type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER
        if (hide) hiddenExplosions++
        return hide
    }

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean {
        val hide = enabled && hideLightning && entity is LightningBolt
        if (hide) hiddenLightning++
        return hide
    }
}
