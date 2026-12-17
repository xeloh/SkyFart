package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.misc.MiningFixes;
import com.skyfart.features.impl.render.SkullPlacement;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Drill Fix: a tool whose data changed is still the tool the block break was started with. Prevent Placing Skulls:
 * no click on the block is sent, and PASS lets the game use the item itself next.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @WrapOperation(method = "sameDestroyTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean skyfart$sameTool(ItemStack held, ItemStack started, Operation<Boolean> original) {
        return original.call(held, started) || MiningFixes.keepsProgress(started, held);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void skyfart$keepSkull(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (SkullPlacement.blocks(player, player.getItemInHand(hand), hit)) cir.setReturnValue(InteractionResult.PASS);
    }
}
