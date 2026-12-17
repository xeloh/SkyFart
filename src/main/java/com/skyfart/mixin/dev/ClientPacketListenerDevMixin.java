package com.skyfart.mixin.dev;

import com.skyfart.dev.PacketMonitor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * `/sf dev`, Mask Outbound Actions: messages and commands of SkyFart's features stop here, before the game signs them
 * and counts them.
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerDevMixin {

    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void skyfart$maskChat(String content, CallbackInfo ci) {
        if (PacketMonitor.getMask() && PacketMonitor.maskAction("chat: " + content)) ci.cancel();
    }

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void skyfart$maskCommand(String command, CallbackInfo ci) {
        if (PacketMonitor.getMask() && PacketMonitor.maskAction("/" + command)) ci.cancel();
    }

    @Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
    private void skyfart$maskUnattendedCommand(String command, Screen screen, CallbackInfo ci) {
        if (PacketMonitor.getMask() && PacketMonitor.maskAction("/" + command)) ci.cancel();
    }
}
