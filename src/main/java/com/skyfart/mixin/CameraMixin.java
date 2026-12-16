package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Camera Utils: the base FOV and a cap below 180 degrees, and the sky that Blindness and Darkness hide. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @ModifyExpressionValue(method = "calculateFov", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"))
    private int skyfart$baseFov(int fov) {
        return CameraUtils.baseFov(fov);
    }

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float skyfart$capFov(float fov) {
        return CameraUtils.result(fov);
    }

    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean skyfart$keepSky(boolean hidesSky) {
        return hidesSky && !CameraUtils.hideBlindness();
    }
}
