package com.skyfart.mixin;

import com.skyfart.features.impl.misc.Nicknames;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every piece of formatted text is broken into characters here before it is drawn or measured (chat, scoreboard,
 * tab list, name tags): strings with a nicknamed player in them are broken up by SkyFart instead.
 */
@Mixin(StringDecomposer.class)
public class StringDecomposerMixin {

    @Inject(
        method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void skyfart$nicknames(String string, int offset, Style currentStyle, Style resetStyle, FormattedCharSink output, CallbackInfoReturnable<Boolean> cir) {
        Nicknames.Nicked nicked = Nicknames.find(string);
        if (nicked != null) cir.setReturnValue(nicked.emit(offset, currentStyle, resetStyle, output));
    }
}
