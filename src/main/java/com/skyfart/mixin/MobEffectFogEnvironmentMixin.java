package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Camera Utils: the Blindness and Darkness fog never applies, so the fog of the water or air around you is used. */
@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin {

    @ModifyReturnValue(method = "isApplicable", at = @At("RETURN"))
    private boolean skyfart$removeBlindness(boolean applicable) {
        return applicable && !CameraUtils.hideBlindness();
    }
}
