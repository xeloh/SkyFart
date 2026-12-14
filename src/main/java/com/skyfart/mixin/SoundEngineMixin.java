package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.skyfart.features.impl.misc.SoundMixer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sound Mixer: the volume a sound starts with (in play; a volume of 0 skips the sound) and the volume it keeps while
 * it plays (updates and refreshes go through calculateVolume(SoundInstance)).
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @ModifyExpressionValue(method = "play", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float skyfart$startVolume(float volume, @Local(argsOnly = true) SoundInstance instance) {
        SoundMixer.played(instance);
        return SoundMixer.volume(instance, volume);
    }

    @ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
    private float skyfart$playingVolume(float volume, @Local(argsOnly = true) SoundInstance instance) {
        return SoundMixer.volume(instance, volume);
    }
}
