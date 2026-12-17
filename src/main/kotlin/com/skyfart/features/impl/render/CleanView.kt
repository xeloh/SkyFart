package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.particle.Particle
import net.minecraft.client.particle.TerrainParticle
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes

/**
 * A clearer view, in one module with sections: particles and world effects ([HideWorldEffects]), item textures
 * ([SkyBlockTextures]), glint and skulls ([NoGlintSkulls], [SkullPlacement]), projectiles ([CleanProjectiles]) and the
 * hunger bar ([HideHunger]). Each part keeps its own switches; this module turns them
 * all on or off, except for [SkyBlockTextures], which has only its own switch. Hooks: `ParticleEngineMixin`, `ClientLevelMixin` (and the parts' hooks). Written for SkyFart.
 */
object CleanView : Module(
    name = "Clean View",
    category = Category.RENDER,
    description = "Hides particles, world effects, SkyBlock item textures, glint, skulls, stray projectiles and the hunger bar; each in its own section.",
) {
    override val legacyNames: List<String> get() = listOf("Hide World Effects", "Disable Glint & Skulls", "Clean Projectiles", "Hide Hunger")
    override val legacySwitches: Map<String, String> get() = mapOf("Hide Hunger" to "Hide Hunger")
    override val legacySettings: Map<String, String> get() = mapOf("SkyBlock Only" to "Hunger: SkyBlock Only")

    init {
        registerSetting(SectionSetting("Particles & Effects"))
    }

    private val breaking by BooleanSetting("Hide Breaking Particles", true, desc = "Hides the block crumbs when blocks are mined or broken (and block dust from landing and sprinting).")
    private val ownSwirls by BooleanSetting("Hide Own Potion Swirls", true, desc = "Hides the potion effect swirls around you, which cover the camera.")
    private val allSwirls by BooleanSetting("Hide All Potion Swirls", false, desc = "Hides potion effect swirls around everyone.")

    init {
        HideWorldEffects.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Item Textures"))
        SkyBlockTextures.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Glint & Skulls"))
        NoGlintSkulls.settings.forEach(::registerSetting)
        SkullPlacement.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Projectiles"))
        CleanProjectiles.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("HUD"))
        HideHunger.settings.forEach(::registerSetting)
    }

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
