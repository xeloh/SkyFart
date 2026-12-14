package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.inventory.InventoryScale;
import com.skyfart.features.impl.inventory.NoCursorReset;
import net.minecraft.client.MouseHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Shadow private double xpos;
    @Shadow private double ypos;

    @Unique private double skyfart$savedX;
    @Unique private double skyfart$savedY;
    @Unique private boolean skyfart$hasSaved;

    /** No Cursor Reset (from Odin, BSD-3-Clause): remember the cursor before grabbing recentres it. */
    @Inject(method = "grabMouse", at = @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;xpos:D", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private void skyfart$saveCursor(CallbackInfo ci) {
        this.skyfart$savedX = this.xpos;
        this.skyfart$savedY = this.ypos;
        this.skyfart$hasSaved = true;
    }

    /** No Cursor Reset: after vanilla centres the position, put the saved one back before the cursor is released. */
    @Inject(method = "releaseMouse", at = @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;ypos:D", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skyfart$restoreCursor(CallbackInfo ci) {
        if (this.skyfart$hasSaved && NoCursorReset.shouldRestoreCursor()) {
            this.xpos = this.skyfart$savedX;
            this.ypos = this.skyfart$savedY;
        }
    }

    /** Inventory Scale: maps the cursor into a scaled container's coordinate space. */
    @ModifyReturnValue(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"))
    private static double skyfart$scaleX(double x) {
        return x / InventoryScale.current();
    }

    @ModifyReturnValue(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"))
    private static double skyfart$scaleY(double y) {
        return y / InventoryScale.current();
    }
}
