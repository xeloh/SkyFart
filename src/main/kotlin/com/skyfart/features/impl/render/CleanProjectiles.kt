package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.AbstractArrowAccessor
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.arrow.AbstractArrow

/**
 * Projectiles out of your way: your own shots stay hidden for their first ticks so they do not flash in front of
 * the camera, arrows lying in the ground are not drawn, and arrows stuck in players are left off their models.
 * Hooks: `EntityRenderDispatcherMixin` (via EntityHider), `AvatarRendererMixin`. Written for SkyFart.
 */
object CleanProjectiles : Module(
    name = "Clean Projectiles",
    category = Category.RENDER,
    description = "Hides your fresh shots, grounded arrows and arrows stuck in players.",
) {
    private val clean by BooleanSetting("Clean Projectiles", true, desc = "Hides your own projectiles for a moment after you shoot.")
    private val delay by NumberSetting("Delay", 2, 1..10, 1, desc = "How long your projectiles stay hidden.", unit = " ticks")
        .withDependency { clean }
    private val grounded by BooleanSetting("Hide Grounded Arrows", true, desc = "Hides arrows lying in blocks.")
    private val stuck by BooleanSetting("Hide Stuck Arrows", true, desc = "Hides arrows and bee stingers stuck in players.")

    @JvmStatic
    fun hideEntity(entity: Entity): Boolean {
        if (!enabled || entity !is Projectile) return false
        if (grounded && entity is AbstractArrow && (entity as AbstractArrowAccessor).`skyfart$isInGround`()) return true
        if (clean && entity.tickCount < delay) {
            val self = mc.player ?: return false
            return entity.owner === self || (entity.owner == null && entity.distanceToSqr(self) < 9.0)
        }
        return false
    }

    @JvmStatic
    fun stuckCount(count: Int): Int = if (enabled && stuck) 0 else count
}
