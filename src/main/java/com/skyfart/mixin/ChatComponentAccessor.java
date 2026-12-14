package com.skyfart.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Read access to the chat's message lists and layout, for Compact Chat and Copy Chat. */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {

    @Accessor("allMessages")
    List<GuiMessage> getSkyfartAllMessages();

    @Accessor("trimmedMessages")
    List<GuiMessage.Line> getSkyfartTrimmedMessages();

    @Accessor("chatScrollbarPos")
    int getSkyfartChatScrollbarPos();

    @Invoker("getScale")
    double skyfartGetScale();

    @Invoker("getWidth")
    int skyfartGetWidth();
}
