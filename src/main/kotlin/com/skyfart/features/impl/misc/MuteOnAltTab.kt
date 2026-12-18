package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting

/**
 * Part of [Tweaks]: mutes the game while its window is in the background (Alt-Tab), or turns it down to a chosen volume. Applied
 * through the Sound Mixer's volume hook (`SoundEngineMixin`), which also updates sounds already playing when focus
 * changes. Written for SkyFart.
 */
object MuteOnAltTab {
    internal const val NAME = "Mute Game Audio on Alt Tab"

    /** Both are registered on [Tweaks], which saves them. */
    internal val setting = BooleanSetting(NAME, false, desc = "Mutes the game while its window is in the background.")
    internal val volume = NumberSetting("Background Volume", 0, 0..100, 5, desc = "Game volume while the window is in the background. 0% mutes it.", unit = "%").withDependency { setting.value }

    private val active get() = Tweaks.enabled && setting.value

    /** Volume multiplier for every sound right now. */
    fun factor(): Float = if (active && !mc.isWindowActive) volume.value / 100f else 1f

    /** Changes when the multiplier changes, so playing sounds can be updated. */
    fun stateKey(): String = "$active|${volume.value}|${mc.isWindowActive}"
}
