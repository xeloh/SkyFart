package com.skyfart.features.impl.render

import net.minecraft.world.entity.Entity

/** Modules that stop entities or their name tags from being drawn, checked in one place. */
object EntityHider {
    /** `EntityRenderDispatcherMixin`: the whole entity. */
    @JvmStatic
    fun hide(entity: Entity): Boolean =
        HideWorldEffects.hideEntity(entity)
            || BlazeSlayer.hideEntity(entity)
            || HidePlayers.hide(entity)
            || NoDeathAnimation.hideEntity(entity)
            || CleanProjectiles.hideEntity(entity)

    /** `EntityRendererMixin`: only the name tag. */
    @JvmStatic
    fun hideName(entity: Entity): Boolean = HideMobNametags.hideName(entity) || NoDeathAnimation.hideName(entity) || Nicknaming.hideName(entity)
}
