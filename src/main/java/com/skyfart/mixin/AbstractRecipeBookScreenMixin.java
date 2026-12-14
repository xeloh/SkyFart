package com.skyfart.mixin;

import com.skyfart.features.impl.inventory.Tweaker;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractRecipeBookScreen.class)
public abstract class AbstractRecipeBookScreenMixin {

    /** Tweaker: adding the recipe book button is the last step of init, so stopping there hides only the button. */
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractRecipeBookScreen;initButton()V"), cancellable = true)
    private void skyfart$hideRecipeBook(CallbackInfo ci) {
        if (Tweaker.shouldHideRecipeBook()) ci.cancel();
    }
}
