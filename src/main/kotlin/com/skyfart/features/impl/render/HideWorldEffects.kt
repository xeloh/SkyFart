package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LightningBolt

/**
 * Part of [CleanView]: hides large explosion particles (the big puffs of TNT, creepers and many SkyBlock abilities)
 * and lightning bolts. Only drawing is affected. Hooks: `ClientLevelMixin`, `EntityRenderDispatcherMixin`.
 */
object HideWorldEffects {
    private val hideExplosions = BooleanSetting("Hide Large Explosions", true, desc = "Hides the large explosion particles.")
    private val hideLightning = BooleanSetting("Hide Lightning", true, desc = "Hides lightning bolts.")

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(hideExplosions, hideLightning)

    /** Particles and bolts skipped, for the self-test. */
    var hiddenExplosions = 0
        private set
    var hiddenLightning = 0
        private set

    @JvmStatic
    fun hideParticle(particle: ParticleOptions): Boolean {
        if (!CleanView.enabled || !hideExplosions.value) return false
        val type = particle.type
        val hide = type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER
        if (hide) hiddenExplosions++
        return hide
    }

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean {
        val hide = CleanView.enabled && hideLightning.value && entity is LightningBolt
        if (hide) hiddenLightning++
        return hide
    }
}
