package com.skyfart.mixin.dev;

import com.mojang.blaze3d.audio.Listener;
import com.skyfart.dev.SelfTest;
import org.lwjgl.openal.AL10;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The self-test is silent: the listener, the last step before the speakers, is set to volume 0. Sounds still play with
 * their own volumes, and the options are not touched, so the Sound Mixer can be tested. Reset runs once per sound engine.
 */
@Mixin(Listener.class)
public class ListenerDevMixin {

    @Inject(method = "reset", at = @At("TAIL"))
    private void skyfart$mute(CallbackInfo ci) {
        if (SelfTest.INSTANCE.getEnabled()) AL10.alListenerf(AL10.AL_GAIN, 0f);
    }
}
