package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Camera Utils: inside lava, the fog is that of the air around it. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {

    @ModifyReturnValue(method = "getFogType", at = @At("RETURN"))
    private FogType skyfart$removeLavaFog(FogType type) {
        return type == FogType.LAVA && CameraUtils.hideLava() ? FogType.ATMOSPHERIC : type;
    }
}
