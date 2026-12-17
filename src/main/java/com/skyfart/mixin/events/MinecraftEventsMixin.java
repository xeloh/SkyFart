package com.skyfart.mixin.events;

import com.skyfart.events.BlockClickEvent;
import com.skyfart.events.BlockInteractEvent;
import com.skyfart.events.EntityInteractEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(Minecraft.class)
public abstract class MinecraftEventsMixin {

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void skyfart$onBlockAttack(CallbackInfoReturnable<Boolean> cir) {
        if (this.hitResult instanceof BlockHitResult blockHitResult) new BlockClickEvent(blockHitResult.getBlockPos()).postAndCatch();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void skyfart$onBlockUse(CallbackInfo ci) {
        if (this.hitResult instanceof BlockHitResult blockHitResult) new BlockClickEvent(blockHitResult.getBlockPos()).postAndCatch();
    }

    @Inject(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"), cancellable = true)
    private void skyfart$cancelBlockUse(CallbackInfo ci) {
        if (!(this.hitResult instanceof BlockHitResult blockHitResult)) return;
        if (new BlockInteractEvent(blockHitResult.getBlockPos()).postAndCatch()) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"), cancellable = true)
    private void skyfart$cancelEntityUse(CallbackInfo ci) {
        if (!(this.hitResult instanceof EntityHitResult entityHitResult)) return;
        if (new EntityInteractEvent(entityHitResult.getLocation(), entityHitResult.getEntity()).postAndCatch()) ci.cancel();
    }
}
