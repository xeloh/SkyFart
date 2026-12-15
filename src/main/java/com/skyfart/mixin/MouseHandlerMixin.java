package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.inventory.InventoryScale;
import com.skyfart.features.impl.inventory.NoCursorReset;
import com.skyfart.features.impl.misc.FarmKeys;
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

    @Unique private boolean skyfart$restored;

    /** No Cursor Reset: after vanilla centres the position, put the saved one back before the cursor is released. */
    @Inject(method = "releaseMouse", at = @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;ypos:D", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skyfart$restoreCursor(CallbackInfo ci) {
        this.skyfart$restored = this.skyfart$hasSaved && NoCursorReset.shouldRestoreCursor();
        if (this.skyfart$restored) {
            this.xpos = this.skyfart$savedX;
            this.ypos = this.skyfart$savedY;
        }
    }

    /**
     * No Cursor Reset: leaving grabbed mode puts the OS cursor back where grabbing started (GLFW restores its saved
     * position, SDL re-centres it), which undoes vanilla's warp. Warp again afterwards so the visible cursor matches
     * the restored position.
     */
    @Inject(method = "releaseMouse", at = @At("TAIL"))
    private void skyfart$syncOsCursor(CallbackInfo ci) {
        if (this.skyfart$restored) {
            this.skyfart$restored = false;
            NoCursorReset.warpOsCursor(this.xpos, this.ypos);
        }
    }

    /** Farm Keys Toggler's Camera Lock. Only called while the mouse is grabbed, so menus keep their cursor. */
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void skyfart$lockCamera(double time, CallbackInfo ci) {
        if (FarmKeys.getCameraLocked()) ci.cancel();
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
