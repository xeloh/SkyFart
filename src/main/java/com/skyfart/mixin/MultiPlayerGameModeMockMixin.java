package com.skyfart.mixin;

import com.skyfart.dev.MockMenus;
import com.skyfart.utils.Dev;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The menus of the Terminal Simulator exist only on the client: a click on one never becomes a packet. */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMockMixin {

    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void skyfart$clickMock(int containerId, int slotNum, int buttonNum, ContainerInput containerInput, Player player, CallbackInfo ci) {
        if (containerId != MockMenus.CONTAINER_ID) return;
        MockMenus.onClick(slotNum, buttonNum, Dev.origin());
        ci.cancel();
    }
}
