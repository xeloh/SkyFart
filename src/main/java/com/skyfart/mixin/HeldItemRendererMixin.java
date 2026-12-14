/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skyfart.features.impl.render.ItemAnimations;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item Animations: the first-person held item. 26.3 renamed ItemInHandRenderer to FirstPersonHandsAndItemsRenderer;
 * the hooked methods are the same in both.
 */
//? if >=26.3 {
@Mixin(net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.ItemInHandRenderer.class)
*///?}
public abstract class HeldItemRendererMixin {

    @ModifyVariable(method = "applyItemArmTransform", at = @At("HEAD"), argsOnly = true)
    private float skyfart$noReequip(float inverseArmHeight) {
        return ItemAnimations.armHeight(inverseArmHeight);
    }

    @Inject(method = "applyItemArmTransform", at = @At("TAIL"))
    private void skyfart$placeItem(PoseStack poseStack, HumanoidArm arm, float inverseArmHeight, CallbackInfo ci) {
        ItemAnimations.transform(poseStack, arm);
    }

    /** Skips the turn toward the mouth (the bobbing before it still plays). */
    @Inject(method = "applyEatTransform", at = @At(value = "INVOKE", target = "Ljava/lang/Math;pow(DD)D"), cancellable = true)
    private void skyfart$noDrinkRotation(CallbackInfo ci) {
        if (ItemAnimations.noDrinkRotation()) ci.cancel();
    }
}
