package com.skyfart.mixin;

import com.skyfart.features.impl.render.LavaOverlay;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lava Overlay: lava uses water's fluid model. Adapted from LayBalt-QOL (The Unlicense). */
@Mixin(FluidStateModelSet.class)
public abstract class FluidStateModelSetMixin {

    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void skyfart$lavaOverlay(FluidState state, CallbackInfoReturnable<FluidModel> cir) {
        FluidModel model = LavaOverlay.model((FluidStateModelSet) (Object) this, state);
        if (model != null) cir.setReturnValue(model);
    }
}
