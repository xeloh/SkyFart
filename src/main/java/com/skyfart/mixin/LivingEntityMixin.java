package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.render.CameraUtils;
import com.skyfart.features.impl.render.ItemAnimations;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Camera Utils: the strength the client draws nausea (screen warp and texture) and Darkness (darkening pulse) with.
 * Item Animations: the local player's swing duration (renamed in 26.3); the item's own duration is passed for Ignore Haste.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @ModifyReturnValue(method = "getEffectBlendFactor", at = @At("RETURN"))
    private float skyfart$removeEffectVisuals(float value, Holder<MobEffect> effect, float partialTicks) {
        return CameraUtils.effectBlend((LivingEntity) (Object) this, effect, value);
    }

    //? if >=26.3 {
    @ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
    private int skyfart$swingDuration(int duration, SwingAnimation animation) {
        return ItemAnimations.swingDuration((LivingEntity) (Object) this, duration, animation.duration());
    }
    //?} else {
    /*@ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
    private int skyfart$swingDuration(int duration) {
        LivingEntity self = (LivingEntity) (Object) this;
        InteractionHand hand = self.swingingArm != null ? self.swingingArm : InteractionHand.MAIN_HAND;
        return ItemAnimations.swingDuration(self, duration, self.getItemInHand(hand).getSwingAnimation().duration());
    }
    *///?}
}
