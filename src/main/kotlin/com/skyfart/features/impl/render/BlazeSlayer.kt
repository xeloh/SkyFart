/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.render.WorldRenderer
import com.skyfart.utils.skyblock.SlayerTracker
import net.minecraft.ChatFormatting
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball
import net.minecraft.world.phys.AABB

/**
 * Cleaner Inferno Demonlord (Blaze Slayer) fights: while your Demonlord is up, every particle and the small
 * fireballs are hidden. Attunement Boxes outline the demons in the color of the attunement their name tag shows
 * (Crystal, Ashen, Auric, Spirit), so you can tell which dagger to use.
 *
 * Ported from DulkirMod-Fabric's Demonlord feature (MPL-2.0): particle and fireball hiding while in the boss, and the
 * attunement colors and box. Changed: fireballs are only not drawn (DulkirMod removes them from the world), and
 * each part has its own switch. Hooks: `ClientLevelMixin`, `EntityRenderDispatcherMixin`.
 */
object BlazeSlayer : Module(
    name = "Blaze Slayer",
    category = Category.SKYBLOCK,
    description = "Clean Demonlord fights: hides particles and fireballs, and colors demons by attunement.",
) {
    private val hideParticles by BooleanSetting("Hide Particles", true, desc = "Hides every particle while your Inferno Demonlord is up.")
    private val hideFireballs by BooleanSetting("Hide Fireballs", true, desc = "Hides small fireballs while your Inferno Demonlord is up.")
    private val attunementBoxes by BooleanSetting("Attunement Boxes", true, desc = "Outlines demons in the color of their attunement.")
    private val boxThickness by NumberSetting("Box Thickness", 3f, 1.0..8.0, 0.5, desc = "Line width of the attunement boxes.", unit = "px")

    private val attunements = listOf(
        "CRYSTAL ♨" to Color(15, 247, 236, 1f),
        "ASHEN ♨" to Color(40, 40, 40, 1f),
        "AURIC ♨" to Color(206, 219, 57, 1f),
        "SPIRIT ♨" to Color(255, 255, 255, 1f),
    )
    private val demonBox = AABB(-0.5, -1.9, -0.5, 0.5, -0.4, 0.5)

    /** Particles hidden, for the self-test. */
    var hiddenParticles = 0
        private set

    private val inDemonlord: Boolean
        get() = SlayerTracker.inBoss && SlayerTracker.bossType.contains("Demonlord")

    init {
        WorldRenderer.onRender {
            if (!enabled || !attunementBoxes || !SlayerTracker.questActive) return@onRender
            val level = mc.level ?: return@onRender
            for (entity in level.entitiesForRendering()) {
                if (entity !is ArmorStand || !entity.hasCustomName()) continue
                val name = ChatFormatting.stripFormatting(entity.customName?.string ?: continue) ?: continue
                val color = attunements.firstOrNull { name.contains(it.first) }?.second ?: continue
                wireBox(demonBox.move(entity.getPosition(partialTick)), color, boxThickness)
            }
        }
    }

    @JvmStatic
    fun hideParticle(@Suppress("UNUSED_PARAMETER") particle: ParticleOptions): Boolean {
        val hide = enabled && hideParticles && inDemonlord
        if (hide) hiddenParticles++
        return hide
    }

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean = enabled && hideFireballs && entity is SmallFireball && inDemonlord
}
