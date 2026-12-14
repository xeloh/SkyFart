package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals;
import com.skyfart.features.impl.inventory.Tweaker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {

    /** Tweaker: hides the held item name shown above the hotbar. */
    @Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideHeldItemName(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (Tweaker.shouldHideHeldItemName()) ci.cancel();
    }

    /** Replace Roman Numerals: the held item name shown above the hotbar. */
    @ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component skyfart$heldItemName(Component name) {
        return ReplaceRomanNumerals.displayName(name);
    }
}
