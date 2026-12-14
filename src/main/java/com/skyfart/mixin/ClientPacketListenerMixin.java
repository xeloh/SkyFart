package com.skyfart.mixin;

import com.skyfart.utils.ServerStats;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TPS and Ping Display: time updates and ping answers. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    /** After the packet has been moved to the client thread, so each update is counted once. */
    @Inject(method = "handleSetTime", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER))
    private void skyfart$timeUpdate(ClientboundSetTimePacket packet, CallbackInfo ci) {
        ServerStats.onTimeUpdate();
    }

    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void skyfart$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        ServerStats.onPong(packet.time());
    }
}
