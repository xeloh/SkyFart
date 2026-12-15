package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.skyfart.features.impl.inventory.ContainerBackground;
import com.skyfart.features.impl.inventory.InventoryScale;
import com.skyfart.features.impl.inventory.ProfileViewer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {

    @Shadow public int width;
    @Shadow public int height;

    /** Inventory Scale: lays a container out in the smaller (or larger) space it is drawn into. */
    @Inject(
        method = {"init(II)V", "resize(II)V"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/Screen;height:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER)
    )
    private void skyfart$inventoryScale(int width, int height, CallbackInfo ci) {
        float scale = InventoryScale.scaleFor((Screen) (Object) this);
        if (scale != 1f) {
            this.width = (int) Math.ceil(width / scale);
            this.height = (int) Math.ceil(height / scale);
        }
    }

    /** Profile Viewer: items in its screens are drawn without custom looks. */
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void skyfart$profileViewer(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, Operation<Void> original) {
        ProfileViewer.draw((Screen) (Object) this, () -> original.call(graphics, mouseX, mouseY, a));
    }

    /** Container Background: replaces the dark gradient behind container screens. */
    @Inject(method = "extractTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void skyfart$containerBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (!((Object) this instanceof AbstractContainerScreen<?>) || !ContainerBackground.INSTANCE.getEnabled()) return;
        int color = ContainerBackground.overlayColor();
        if ((color >>> 24) != 0) graphics.fill(0, 0, this.width, this.height, color);
        ci.cancel();
    }
}
