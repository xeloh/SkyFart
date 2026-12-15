package com.skyfart.mixin;

import com.skyfart.features.impl.misc.Reconnect;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

/** Reconnect: on a server, the Disconnect button asks first. It is the first button built after its label is looked up. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin {

    @ModifyArg(
        method = "createPauseMenu",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;"),
        slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/CommonComponents;disconnectButtonLabel(Z)Lnet/minecraft/network/chat/Component;")),
        index = 1
    )
    private Button.OnPress skyfart$confirmDisconnect(Button.OnPress disconnect) {
        return button -> {
            if (!Reconnect.confirm((PauseScreen) (Object) this, () -> disconnect.onPress(button))) disconnect.onPress(button);
        };
    }
}
