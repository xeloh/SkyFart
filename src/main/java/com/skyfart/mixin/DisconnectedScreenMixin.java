package com.skyfart.mixin;

import com.skyfart.features.impl.misc.Reconnect;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Reconnect: the third element init adds itself is the back button, after the title and the reason. */
@Mixin(DisconnectedScreen.class)
public class DisconnectedScreenMixin {

    @Shadow @Final private Screen parent;

    @ModifyArg(
        method = "init",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/LinearLayout;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;", ordinal = 2)
    )
    private LayoutElement skyfart$addReconnect(LayoutElement back) {
        return Reconnect.row(back, this.parent);
    }
}
