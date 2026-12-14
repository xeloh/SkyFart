package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Mutes the game while its window is in the background (Alt-Tab), or turns it down to a chosen volume. Applied
 * through the Sound Mixer's volume hook (`SoundEngineMixin`), which also updates sounds already playing when focus
 * changes. Written for SkyFart.
 */
object MuteOnAltTab : Module(
    name = "Mute Game Audio on Alt Tab",
    category = Category.AUDIO_MISC,
    description = "Mutes the game while its window is in the background.",
) {
    private val backgroundVolume by NumberSetting("Background Volume", 0, 0..100, 5, desc = "Game volume while the window is in the background. 0% mutes it.", unit = "%")

    /** Volume multiplier for every sound right now. */
    fun factor(): Float = if (enabled && !mc.isWindowActive) backgroundVolume / 100f else 1f

    /** Changes when the multiplier changes, so playing sounds can be updated. */
    fun stateKey(): String = "$enabled|$backgroundVolume|${mc.isWindowActive}"
}
