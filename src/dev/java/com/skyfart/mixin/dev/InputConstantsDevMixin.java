package com.skyfart.mixin.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.skyfart.dev.SelfTest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The self-test leaves the computer's mouse cursor alone: the game still notes that it has it, but never moves or locks it. */
@Mixin(InputConstants.class)
public class InputConstantsDevMixin {

    //? if >=26.3 {
    @Inject(method = {"grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
    private static void skyfart$leaveCursor(Window window, double x, double y, CallbackInfo ci) {
        if (SelfTest.INSTANCE.getEnabled()) ci.cancel();
    }
    //?} else {
    /*@Inject(method = "grabOrReleaseMouse", at = @At("HEAD"), cancellable = true)
    private static void skyfart$leaveCursor(Window window, int mode, double x, double y, CallbackInfo ci) {
        if (SelfTest.INSTANCE.getEnabled()) ci.cancel();
    }
    *///?}
}
