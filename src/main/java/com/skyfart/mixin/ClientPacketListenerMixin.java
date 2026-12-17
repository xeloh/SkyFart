package com.skyfart.mixin;

import com.skyfart.features.impl.render.EtherwarpDisplay;
import com.skyfart.features.impl.render.HitParticles;
import com.skyfart.utils.ServerStats;
import com.skyfart.utils.skyblock.SlayerTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TPS and Ping Display: time updates and ping answers. Slayer tracking: the boss spawn sound. Etherwarp Display:
 * drops the server's Etherwarp sound after SkyFart already played it.
 */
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

    /** On the client thread, before the sound plays. */
    @Inject(method = "handleSoundEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
    private void skyfart$sound(ClientboundSoundPacket packet, CallbackInfo ci) {
        SlayerTracker.onSound(packet);
        if (EtherwarpDisplay.cancelSound(packet)) ci.cancel();
    }

    /** Hit Particles: crit and sharpness particles the server sends are dropped when turned off. */
    @Inject(method = "handleParticleEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
    private void skyfart$particles(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        //? if >=26.3 {
        if (HitParticles.blocked(packet.particle())) ci.cancel();
        //?} else {
        /*if (HitParticles.blocked(packet.getParticle())) ci.cancel();
        *///?}
    }

    /**
     * Camera Utils: no "Loading terrain..." screen. The menu that was open closes as with it. The listener itself waits for
     * the chunks and then tells the server that the player is loaded, so that stays as it is.
     */
    @WrapOperation(method = "startWaitingForNewLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"))
    private void skyfart$skipLoadingScreen(Minecraft minecraft, Screen screen, Operation<Void> original) {
        if (CameraUtils.hideLoading()) minecraft.gui.setScreen(null);
        else original.call(minecraft, screen);
    }
}
