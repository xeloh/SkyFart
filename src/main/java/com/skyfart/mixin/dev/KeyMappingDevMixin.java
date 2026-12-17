package com.skyfart.mixin.dev;

import com.mojang.blaze3d.platform.InputConstants;
import com.skyfart.dev.PacketMonitor;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** `/sf dev`, Mask Outbound Actions: key presses made by SkyFart's features instead of by you. Releases always go through. */
@Mixin(KeyMapping.class)
public class KeyMappingDevMixin {

    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void skyfart$maskClick(InputConstants.Key key, CallbackInfo ci) {
        if (PacketMonitor.getMask() && PacketMonitor.maskAction("press " + key.getName())) ci.cancel();
    }

    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void skyfart$maskSet(InputConstants.Key key, boolean state, CallbackInfo ci) {
        if (state && PacketMonitor.getMask() && PacketMonitor.maskAction("hold " + key.getName())) ci.cancel();
    }

    @Inject(method = "setDown", at = @At("HEAD"), cancellable = true)
    private void skyfart$maskSetDown(boolean down, CallbackInfo ci) {
        if (down && PacketMonitor.getMask() && PacketMonitor.maskAction("hold " + ((KeyMapping) (Object) this).getName())) ci.cancel();
    }
}
