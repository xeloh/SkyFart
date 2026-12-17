package com.skyfart.mixin.events;

import com.mojang.blaze3d.platform.InputConstants;
import com.skyfart.events.InputEvent;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(KeyMapping.class)
public class KeyMappingEventsMixin {

    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void skyfart$onKeyPressed(InputConstants.Key key, CallbackInfo ci) {
        if (new InputEvent(key).postAndCatch()) ci.cancel();
    }
}
