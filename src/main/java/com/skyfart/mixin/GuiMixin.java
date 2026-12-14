package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.inventory.InventoryScale;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class GuiMixin {

    /** Inventory Scale: draws container screens with their own scale. Mouse coordinates are already scaled (MouseHandlerMixin). */
    @WrapOperation(
        method = "extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V")
    )
    private void skyfart$inventoryScale(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
        float scale = InventoryScale.scaleFor(screen);
        if (scale == 1f) {
            original.call(screen, graphics, mouseX, mouseY, partialTick);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        InventoryScale.setRenderScale(scale);
        try {
            original.call(screen, graphics, mouseX, mouseY, partialTick);
        } finally {
            InventoryScale.setRenderScale(1f);
            graphics.pose().popMatrix();
        }
    }
}
