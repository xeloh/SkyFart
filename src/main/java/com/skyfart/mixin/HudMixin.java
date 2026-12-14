package com.skyfart.mixin;

import com.skyfart.features.impl.inventory.Tweaker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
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
}
