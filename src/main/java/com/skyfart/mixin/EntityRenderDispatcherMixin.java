package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.features.impl.render.BlazeSlayer;
import com.skyfart.features.impl.render.HideWorldEffects;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hide World Effects (lightning bolts) and Blaze Slayer (small fireballs in the boss) are not drawn. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean skyfart$hideLightning(boolean shouldRender, @Local(argsOnly = true) Entity entity) {
        return shouldRender && !HideWorldEffects.hideEntity(entity) && !BlazeSlayer.hideEntity(entity);
    }
}
