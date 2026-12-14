package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Placeholder for the Chat batch: exercises boolean and text settings. */
object ChatFilter : Module(
    name = "Chat Filter",
    category = Category.CHAT,
    description = "Placeholder: hides chat messages you don't want to see.",
) {
    val hideJoinMessages by BooleanSetting("Hide Join Messages", true, desc = "Hides guild and friend join/leave messages.")
    val hideBoopMessages by BooleanSetting("Hide Boops", false, desc = "Hides boop messages.")
    val customFilter by StringSetting("Custom Filter", "", 64, desc = "Messages containing this text are hidden.", placeholder = "Text to hide...")
}
