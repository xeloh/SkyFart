/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.features.impl.misc.MiningFixes;
import com.skyfart.features.impl.render.ItemAnimations;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Item Animations: the attack-strength dip of the held item, eased each tick. 26.3 moved that tick from
 * ItemInHandRenderer to FirstPersonHandsAndItems.
 */
//? if >=26.3 {
@Mixin(net.minecraft.client.player.FirstPersonHandsAndItems.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.ItemInHandRenderer.class)
*///?}
public abstract class HeldItemTickMixin {

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float skyfart$noAttackDip(float scale) {
        return ItemAnimations.swapScale(scale);
    }

    /** Drill Fix: a tool that only had its data changed is swapped in without the dip. */
    @ModifyReturnValue(method = "shouldInstantlyReplaceVisibleItem", at = @At("RETURN"))
    private boolean skyfart$sameTool(boolean instantly, @Local(argsOnly = true, ordinal = 0) ItemStack shown, @Local(argsOnly = true, ordinal = 1) ItemStack next) {
        return instantly || MiningFixes.isSameTool(shown, next);
    }
}
