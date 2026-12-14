package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors

/** Placeholder for the Chat batch: exercises selector and color settings. */
object ChatTimestamps : Module(
    name = "Chat Timestamps",
    category = Category.CHAT,
    description = "Placeholder: adds a timestamp in front of chat messages.",
) {
    enum class Format(private val label: String) {
        TWELVE_HOUR("12 Hour"),
        TWENTY_FOUR_HOUR("24 Hour"),
        WITH_SECONDS("24 Hour + Seconds");

        override fun toString(): String = label
    }

    val format by SelectorSetting("Format", Format.TWENTY_FOUR_HOUR, desc = "How the timestamp is written.")
    val color by ColorSetting("Color", Colors.MINECRAFT_GRAY, desc = "Colour of the timestamp.")
}
