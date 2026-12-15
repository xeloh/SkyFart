package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skyfart.features.impl.misc.StreamerTags;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Streamer Mode: masks players while a chat message is split into lines. The stored message stays as it came. */
@Mixin(GuiMessage.class)
public abstract class GuiMessageMixin {

    @ModifyExpressionValue(
        method = "splitLines",
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;content:Lnet/minecraft/network/chat/Component;", opcode = Opcodes.GETFIELD)
    )
    private Component skyfart$maskPlayers(Component content) {
        return StreamerTags.maskChat(content);
    }
}
