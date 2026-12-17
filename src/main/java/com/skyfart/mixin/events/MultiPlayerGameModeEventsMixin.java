package com.skyfart.mixin.events;

import com.skyfart.events.UseItemOnPostEvent;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeEventsMixin {

    @Inject(method = "useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;", at = @At("RETURN"))
    void useItemOnReturn(LocalPlayer player, InteractionHand hand, BlockHitResult blockHit, CallbackInfoReturnable<InteractionResult> cir) {
        new UseItemOnPostEvent(hand, blockHit, cir.getReturnValue()).postAndCatch();
    }
}
