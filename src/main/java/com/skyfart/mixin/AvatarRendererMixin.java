package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.skyfart.features.impl.render.CleanProjectiles;
import com.skyfart.features.impl.render.PlayerSize;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Player Size: scales the player model in the renderer's scale step.
 * Adapted from LayBalt-QOL (The Unlicense), from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

    @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("HEAD"))
    private void skyfart$playerSize(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
        PlayerSize.scaleHook(state, poseStack);
    }

    /** Clean Projectiles: arrows and stingers stuck in players are left off the model. */
    @ModifyExpressionValue(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = {@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Avatar;getArrowCount()I"), @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Avatar;getStingerCount()I")})
    private int skyfart$stuckArrows(int count) {
        return CleanProjectiles.stuckCount(count);
    }
}
