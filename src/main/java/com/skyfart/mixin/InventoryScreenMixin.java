package com.skyfart.mixin;

import com.skyfart.features.impl.inventory.InventoryButtons;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    /** Inventory Buttons: no "Crafting" title where a button covers half of it. */
    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideCoveredTitle(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (InventoryButtons.coversTitle((InventoryScreen) (Object) this)) ci.cancel();
    }
}
