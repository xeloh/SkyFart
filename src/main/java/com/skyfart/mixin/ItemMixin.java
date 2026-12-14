package com.skyfart.mixin;

import com.skyfart.features.impl.hud.CooldownDisplay;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cooldown Display: shows a running ability cooldown as the item's durability bar. */
@Mixin(Item.class)
public abstract class ItemMixin {

    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true)
    private void skyfart$cooldownBarVisible(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        Boolean visible = CooldownDisplay.barVisible(stack);
        if (visible != null) cir.setReturnValue(visible);
    }

    @Inject(method = "getBarWidth", at = @At("HEAD"), cancellable = true)
    private void skyfart$cooldownBarWidth(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        Integer width = CooldownDisplay.barWidth(stack);
        if (width != null) cir.setReturnValue(width);
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true)
    private void skyfart$cooldownBarColor(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        Integer color = CooldownDisplay.barColor(stack);
        if (color != null) cir.setReturnValue(color);
    }
}
