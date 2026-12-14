package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * Stops drawing mobs once they die, instead of the red tip-over animation, and hides the tags that are left showing
 * 0 health.
 *
 * Hiding dying mobs and their name tag (the armor stand spawned right after the mob, so with the id one higher) is
 * ported from Odin's RenderOptimizer (BSD-3-Clause, Copyright (c) 2025, odtheking). The 0 health tag check is
 * SkyFart's. Hooks: `EntityRenderDispatcherMixin` (via EntityHider), `EntityRendererMixin`.
 */
object NoDeathAnimation : Module(
    name = "No Death Animation",
    category = Category.RENDER,
    description = "Hides dying mobs instead of their death animation, and 0❤ name tags.",
) {
    private val hideDying by BooleanSetting("Hide Dying Mobs", true, desc = "Mobs vanish when they die instead of tipping over in red.")
    private val hideDyingTags by BooleanSetting("Hide Their Tags", true, desc = "Also hides the name tag of a dying mob.")
    private val hideZero by BooleanSetting("Hide 0❤ Nametags", true, desc = "Hides name tags that show a mob at 0 health.")

    /** Health at zero: "0❤" or "0/1.5M❤", not preceded by another digit. */
    private val zeroHealth = Regex("""(?<![\d.,])0(?:/[\d.,]+[kKmMbB]?)?❤""")

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean =
        enabled && hideDying && entity is LivingEntity && entity !is ArmorStand && entity !== mc.player && entity.isDeadOrDying

    @JvmStatic
    fun hideName(entity: Entity): Boolean {
        if (!enabled || entity !is ArmorStand) return false
        if (hideDyingTags && (entity.level().getEntity(entity.id - 1) as? LivingEntity)?.isDeadOrDying == true) return true
        if (!hideZero) return false
        val name = HideMobNametags.plainName(entity) ?: return false
        return zeroHealth.containsMatchIn(name)
    }
}
