package com.skyfart.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.skyfart.features.ModuleManager;
import com.skyfart.features.impl.misc.FarmKeys;
import com.skyfart.utils.HeldKeys;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fires module keybinds on key/mouse presses outside of screens, and tracks which keys are held. Farm Keys Toggler:
 * presses of an overridden key go no further, so the key binds Minecraft has on it stay up.
 * Press hook ported from Odin's KeyBindingMixin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
@Mixin(KeyMapping.class)
public class KeyMappingMixin {

    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void skyfart$onKeyPressed(InputConstants.Key key, CallbackInfo ci) {
        ModuleManager.INSTANCE.onKeyPressed(key);
        if (FarmKeys.overrides(key)) ci.cancel();
    }

    /** Releases always go through, so a key pressed before the override started cannot get stuck. */
    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void skyfart$onKeySet(InputConstants.Key key, boolean state, CallbackInfo ci) {
        HeldKeys.set(key, state);
        if (state && FarmKeys.overrides(key)) ci.cancel();
    }

    @Inject(method = "releaseAll", at = @At("HEAD"))
    private static void skyfart$onReleaseAll(CallbackInfo ci) {
        HeldKeys.clear();
    }
}
