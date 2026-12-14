package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.particle.Particle
import net.minecraft.client.particle.ParticleEngine
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import kotlin.random.Random

/**
 * Hit particles: turn the crit stars and sharpness (enchanted hit) sparks on or off, spawn more or fewer of them and
 * resize them.
 *
 * Ported from LayBalt-QOL's ParticleMultiplier (The Unlicense): the chance to drop or copy a particle and the
 * resize when it is created, here limited to the two hit particle types. Hook: `ParticleEngineMixin`.
 */
object HitParticles : Module(
    name = "Hit Particles",
    category = Category.RENDER,
    description = "Shows, hides, multiplies and resizes crit and sharpness hit particles.",
) {
    private val crit by BooleanSetting("Crit Particles", true, desc = "Shows the crit stars when you or others land a critical hit.")
    private val sharpness by BooleanSetting("Sharpness Particles", true, desc = "Shows the blue sparks of enchanted (sharpness) hits.")
    private val multiplier by NumberSetting("Multiplier", 1f, 0.0..5.0, 0.1, desc = "How many hit particles spawn: 0.5 is half, 2 is twice as many.", unit = "x")
    private val spread by NumberSetting("Copy Spread", 0.15f, 0.0..1.0, 0.05, desc = "How far extra copies scatter around the original.", unit = " blocks")
        .withDependency { multiplier > 1f }
    private val scale by NumberSetting("Scale", 1f, 0.25..4.0, 0.05, desc = "Size of the hit particles.", unit = "x")

    private var copying = false

    private fun isCrit(options: ParticleOptions) = options.type == ParticleTypes.CRIT
    private fun isSharpness(options: ParticleOptions) = options.type == ParticleTypes.ENCHANTED_HIT

    /** True when the particle is not created: its type is turned off, or a multiplier below 1 dropped it. */
    @JvmStatic
    fun skip(options: ParticleOptions): Boolean {
        if (!enabled) return false
        val critHit = isCrit(options)
        if (!critHit && !isSharpness(options)) return false
        if (if (critHit) !crit else !sharpness) return true
        return !copying && multiplier < 1f && Random.nextFloat() >= multiplier
    }

    @JvmStatic
    fun created(engine: ParticleEngine, options: ParticleOptions, particle: Particle, x: Double, y: Double, z: Double, xd: Double, yd: Double, zd: Double) {
        if (!enabled || (!isCrit(options) && !isSharpness(options))) return
        if (scale != 1f) particle.scale(scale)
        if (copying || multiplier <= 1f) return
        val extra = multiplier - 1f
        val copies = extra.toInt() + if (Random.nextFloat() < extra % 1f) 1 else 0
        val s = spread.toDouble()
        copying = true
        try {
            repeat(copies) {
                engine.createParticle(options, x + (Random.nextDouble() - 0.5) * 2 * s, y + (Random.nextDouble() - 0.5) * 2 * s,
                    z + (Random.nextDouble() - 0.5) * 2 * s, xd, yd, zd)
            }
        } finally {
            copying = false
        }
    }
}
