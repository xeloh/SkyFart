package com.skyfart.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.skyfart.features.ModuleManager;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fires module keybinds on key/mouse presses outside of screens.
 * Ported from Odin's KeyBindingMixin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
@Mixin(KeyMapping.class)
public class KeyMappingMixin {

    @Inject(method = "click", at = @At("HEAD"))
    private static void skyfart$onKeyPressed(InputConstants.Key key, CallbackInfo ci) {
        ModuleManager.INSTANCE.onKeyPressed(key);
    }
}
