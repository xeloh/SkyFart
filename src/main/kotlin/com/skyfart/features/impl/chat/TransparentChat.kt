package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Removes the black boxes behind chat lines and the chat input (hooks: `ChatComponentMixin`, `ChatScreenMixin`). */
object TransparentChat : Module(
    name = "Transparent Chat",
    category = Category.CHAT,
    description = "Makes the chat background and the chat input field transparent.",
) {
    private val transparentBackground by BooleanSetting("Transparent Background", true, desc = "Removes the dark background behind chat messages.")
    private val transparentInput by BooleanSetting("Transparent Input", true, desc = "Removes the dark background behind the chat input field.")

    @JvmStatic
    fun backgroundOpacity(original: Float): Float = if (enabled && transparentBackground) 0f else original

    @JvmStatic
    fun inputColor(original: Int): Int = if (enabled && transparentInput) 0 else original
}
