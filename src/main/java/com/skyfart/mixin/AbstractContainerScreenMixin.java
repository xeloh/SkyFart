package com.skyfart.mixin;

import com.skyfart.features.impl.inventory.ScrollableTooltips;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Shadow protected Slot hoveredSlot;

    /** Scrollable Tooltips: the wheel moves the hovered item's tooltip instead of reaching the container. */
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void skyfart$scrollTooltip(double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        if (ScrollableTooltips.onScroll(this.hoveredSlot, scrollX, scrollY)) cir.setReturnValue(true);
    }

    /** Scrollable Tooltips: notice when another slot is hovered so the scroll can reset. */
    @Inject(method = "extractTooltip", at = @At("HEAD"))
    private void skyfart$trackHoveredSlot(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        ScrollableTooltips.onHover(this.hoveredSlot);
    }
}
