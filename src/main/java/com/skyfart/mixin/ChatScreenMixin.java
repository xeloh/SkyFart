package com.skyfart.mixin;

import com.skyfart.features.impl.chat.CopyChat;
import com.skyfart.features.impl.chat.TransparentChat;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {

    /** Copy Chat: copies the clicked line before vanilla handles the click. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void skyfart$copyChat(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (CopyChat.onClick(event)) cir.setReturnValue(true);
    }

    /** Transparent Chat: colour of the box behind the chat input field. */
    @ModifyArg(
        method = "extractRenderState",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0),
        index = 4
    )
    private int skyfart$transparentInput(int color) {
        return TransparentChat.inputColor(color);
    }
}
