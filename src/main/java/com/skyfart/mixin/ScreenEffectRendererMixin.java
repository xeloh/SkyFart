package com.skyfart.mixin;

import com.skyfart.features.impl.overlay.OverlayTweaks;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Overlay Tweaks: the first-person fire and underwater overlays. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {

    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
    private static void skyfart$hideFire(CallbackInfo ci) {
        if (OverlayTweaks.hideFire()) ci.cancel();
    }

    @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
    private static void skyfart$hideWater(CallbackInfo ci) {
        if (OverlayTweaks.hideWater()) ci.cancel();
    }
}
