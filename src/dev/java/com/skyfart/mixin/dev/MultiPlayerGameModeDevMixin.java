package com.skyfart.mixin.dev;

import com.skyfart.dev.MockMenus;
import com.skyfart.dev.PacketMonitor;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * `/sf dev`: with Mask Outbound Actions, menu clicks of SkyFart's features are only reported. Stopped before the client moves any item, so the menu stays as the server knows it.
 */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeDevMixin {

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void skyfart$maskClick(int containerId, int slotNum, int buttonNum, ContainerInput containerInput, Player player, CallbackInfo ci) {
        if (containerId != MockMenus.CONTAINER_ID && PacketMonitor.getMask() && PacketMonitor.maskAction("click on slot " + slotNum)) ci.cancel();
    }
}
