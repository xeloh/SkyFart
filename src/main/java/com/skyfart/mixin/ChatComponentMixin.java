package com.skyfart.mixin;

import com.skyfart.features.impl.chat.CompactChat;
import com.skyfart.features.impl.chat.TransparentChat;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

    /** Compact Chat: appends the (xN) counter to a repeated message before it is laid out. */
    @ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
    private Component skyfart$compactChat(Component contents) {
        return CompactChat.onAddMessage((ChatComponent) (Object) this, contents);
    }

    /** Compact Chat: removes the earlier copy once the new message is in the history. */
    @Inject(method = "addMessageToQueue", at = @At("TAIL"))
    private void skyfart$compactChatQueued(GuiMessage message, CallbackInfo ci) {
        CompactChat.onMessageQueued((ChatComponent) (Object) this, message);
    }

    /** Transparent Chat: the third float local of the layout pass is the line background opacity. */
    @ModifyVariable(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At("STORE"),
        ordinal = 2
    )
    private float skyfart$transparentChat(float backgroundOpacity) {
        return TransparentChat.backgroundOpacity(backgroundOpacity);
    }
}
