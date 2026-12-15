package com.skyfart.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.features.impl.misc.Nicknames;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Every piece of formatted text is broken into characters here before it is drawn (chat, scoreboard, tab list,
 * name tags): shows nicknames instead of usernames.
 */
@Mixin(StringDecomposer.class)
public class StringDecomposerMixin {
    @ModifyVariable(
        method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
        at = @At("HEAD"),
        argsOnly = true
    )
    private static String skyfart$nicknames(String string, @Local(argsOnly = true) int offset) {
        // Callers that start part-way into the string index the original, so leave those alone.
        return offset == 0 ? Nicknames.replace(string) : string;
    }
}
