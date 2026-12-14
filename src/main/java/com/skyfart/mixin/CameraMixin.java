package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.render.CustomFov;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom FOV: the base FOV and a cap below 180 degrees. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @ModifyExpressionValue(method = "calculateFov", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"))
    private int skyfart$baseFov(int fov) {
        return CustomFov.baseFov(fov);
    }

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float skyfart$capFov(float fov) {
        return CustomFov.result(fov);
    }
}
