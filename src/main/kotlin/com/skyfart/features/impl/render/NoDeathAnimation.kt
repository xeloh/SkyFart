package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * Part of [CleanMobs]: stops drawing mobs once they die, instead of the red tip-over animation, and hides the tags
 * that are left showing 0 health.
 *
 * Hiding dying mobs and their name tag (the armor stand spawned right after the mob, so with the id one higher) is
 * ported from Odin's RenderOptimizer (BSD-3-Clause, Copyright (c) 2025, odtheking). The 0 health tag check is
 * SkyFart's. Hooks: `EntityRenderDispatcherMixin` (via EntityHider), `EntityRendererMixin`.
 */
object NoDeathAnimation {
    private val hideDying = BooleanSetting("Hide Dying Mobs", true, desc = "Mobs vanish when they die instead of tipping over in red.")
    private val hideDyingTags = BooleanSetting("Hide Their Tags", true, desc = "Also hides the name tag of a dying mob.")
    private val hideZero = BooleanSetting("Hide 0❤ Nametags", true, desc = "Hides name tags that show a mob at 0 health.")

    /** Registered on [CleanMobs], which saves them. */
    val settings: List<Setting<*>> = listOf(hideDying, hideDyingTags, hideZero)

    /** Health at zero: "0❤" or "0/1.5M❤", not preceded by another digit. */
    private val zeroHealth = Regex("""(?<![\d.,])0(?:/[\d.,]+[kKmMbB]?)?❤""")

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean =
        CleanMobs.enabled && hideDying.value && entity is LivingEntity && entity !is ArmorStand && entity !== mc.player && entity.isDeadOrDying

    @JvmStatic
    fun hideName(entity: Entity): Boolean {
        if (!CleanMobs.enabled || entity !is ArmorStand) return false
        // tickCount: an entity only made to be drawn in a menu has no id, and reading it would throw
        if (hideDyingTags.value && entity.tickCount > 0 && (entity.level().getEntity(entity.id - 1) as? LivingEntity)?.isDeadOrDying == true) return true
        if (!hideZero.value) return false
        val name = HideMobNametags.plainName(entity) ?: return false
        return zeroHealth.containsMatchIn(name)
    }
}
