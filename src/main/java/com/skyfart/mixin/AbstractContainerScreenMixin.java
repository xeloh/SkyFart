package com.skyfart.mixin;

import com.skyfart.features.impl.inventory.ContainerHooks;
import com.skyfart.features.impl.inventory.ScrollableTooltips;
import com.skyfart.features.impl.inventory.StorageOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ContainerInput;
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

    private AbstractContainerScreen<?> skyfart$self() {
        return (AbstractContainerScreen<?>) (Object) this;
    }

    /** Storage Overlay scrolls its pages; otherwise Scrollable Tooltips moves the hovered item's tooltip. */
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void skyfart$scroll(double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        if (StorageOverlay.onScroll(skyfart$self(), x, y, scrollY)) cir.setReturnValue(true);
        else if (ScrollableTooltips.onScroll(this.hoveredSlot, scrollX, scrollY)) cir.setReturnValue(true);
    }

    /** Scrollable Tooltips: notice when another slot is hovered so the scroll can reset. */
    @Inject(method = "extractTooltip", at = @At("HEAD"))
    private void skyfart$trackHoveredSlot(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        ScrollableTooltips.onHover(this.hoveredSlot);
    }

    /** Protect Item: every slot click (mouse, drop key, number keys, drags) passes through here. */
    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void skyfart$slotClicked(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        if (ContainerHooks.onSlotClicked(skyfart$self(), slot, slotId, button, input)) ci.cancel();
    }

    /** Slot overlays (Protect Item, Slot Binding) and Container Value, above the items but below the carried item. */
    @Inject(method = "extractContents", at = @At("TAIL"))
    private void skyfart$afterContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        ContainerHooks.afterContents(skyfart$self(), graphics, mouseX, mouseY);
    }

    // --- Storage Overlay: replaces the container's own drawing and mouse handling while it is shown.

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void skyfart$storageRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if (StorageOverlay.render(skyfart$self(), graphics, mouseX, mouseY)) ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void skyfart$storageClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (StorageOverlay.mouseClicked(skyfart$self(), event)) cir.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void skyfart$storageRelease(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (StorageOverlay.isShown(skyfart$self())) cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void skyfart$storageDrag(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (StorageOverlay.isShown(skyfart$self())) cir.setReturnValue(true);
    }
}
