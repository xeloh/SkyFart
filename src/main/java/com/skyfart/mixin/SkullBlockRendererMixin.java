package com.skyfart.mixin;

import com.skyfart.features.impl.render.NoGlintSkulls;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Disable Glint & Skulls: placed skulls and heads are not drawn. */
@Mixin(SkullBlockRenderer.class)
public abstract class SkullBlockRendererMixin {

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void skyfart$hidePlaced(CallbackInfo ci) {
        if (NoGlintSkulls.hidePlaced()) ci.cancel();
    }
}
