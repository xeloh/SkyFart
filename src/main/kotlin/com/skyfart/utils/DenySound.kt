package com.skyfart.utils

import com.skyfart.SkyFart.mc
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents

/** A quiet low note for a click SkyFart stopped. Played on the client only, at the Sound Mixer's volume. */
object DenySound {
    private const val PITCH = 0.6f
    private const val VOLUME = 0.35f

    fun play() {
        mc.execute { mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), PITCH, VOLUME)) }
    }
}
