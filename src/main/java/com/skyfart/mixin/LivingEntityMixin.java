package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.overlay.OverlayTweaks;
import com.skyfart.features.impl.render.ItemAnimations;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Overlay Tweaks: the nausea strength the client draws the screen warp and texture with.
 * Item Animations: the local player's swing duration (renamed in 26.3).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @ModifyReturnValue(method = "getEffectBlendFactor", at = @At("RETURN"))
    private float skyfart$removeNausea(float value, Holder<MobEffect> effect, float partialTicks) {
        return OverlayTweaks.effectBlend((LivingEntity) (Object) this, effect, value);
    }

    //? if >=26.3 {
    @ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
    //?} else {
    /*@ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
    *///?}
    private int skyfart$swingDuration(int duration) {
        return ItemAnimations.swingDuration((LivingEntity) (Object) this, duration);
    }
}
