package com.skyfart.mixin;

import com.skyfart.features.impl.render.Fullbright;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fullbright: raises the ambient light and gamma the lightmap is built from. The lightmap adds sky and block light
 * on top of the ambient light, so nothing is drawn darker than it. Idea from LayBalt-QOL's Fullbright.
 */
@Mixin(Lightmap.class)
public abstract class LightmapMixin {

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private LightmapRenderState skyfart$fullbright(LightmapRenderState state) {
        return Fullbright.apply(state);
    }
}
