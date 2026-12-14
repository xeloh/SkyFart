package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.features.impl.render.EntityHider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Entities that SkyFart modules hide are not drawn (see EntityHider). */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean skyfart$hideLightning(boolean shouldRender, @Local(argsOnly = true) Entity entity) {
        return shouldRender && !EntityHider.hide(entity);
    }
}
