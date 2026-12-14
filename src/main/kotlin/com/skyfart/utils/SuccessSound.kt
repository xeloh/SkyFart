package com.skyfart.utils

import com.skyfart.SkyFart.mc
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents

/**
 * The Hypixel Etherwarp sound, used by SkyFart as a short "done" cue: the ender dragon hurt sound at the pitch
 * Hypixel plays for a successful Etherwarp. Sound and pitch as identified by LayBalt-QOL's Etherwarp feature
 * (The Unlicense).
 */
object SuccessSound {
    private const val ETHERWARP_PITCH = 0.53968257f
    private const val VOLUME = 1f

    /** Plays the sound on the client only, from any thread. */
    fun play() {
        mc.execute { mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.ENDER_DRAGON_HURT, ETHERWARP_PITCH, VOLUME)) }
    }
}
