package com.skyfart.features.impl.audio

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Placeholder for the Audio & Misc batch. */
object SoundTweaks : Module(
    name = "Sound Tweaks",
    category = Category.AUDIO_MISC,
    description = "Placeholder: mutes or changes the volume of noisy SkyBlock sounds.",
) {
    val volume by NumberSetting("Volume", 100, 0..200, 5, desc = "Volume of the affected sounds.", unit = "%")
    val muteAbilities by BooleanSetting("Mute Ability Sounds", false, desc = "Mutes item ability sounds.")
}
