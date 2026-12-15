package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting

/**
 * Part of [ChatTweaks]: removes the black boxes behind chat lines and the chat input (hooks: `ChatComponentMixin`,
 * `ChatScreenMixin`).
 */
object TransparentChat {
    private val background = BooleanSetting("Clear Background", true, desc = "Removes the dark background behind chat messages.")
    private val input = BooleanSetting("Clear Input Box", true, desc = "Removes the dark background behind the chat input field.")

    /** Registered on [ChatTweaks], which saves them. */
    val settings: List<Setting<*>> = listOf(background, input)

    @JvmStatic
    fun backgroundOpacity(original: Float): Float = if (ChatTweaks.enabled && background.value) 0f else original

    @JvmStatic
    fun inputColor(original: Int): Int = if (ChatTweaks.enabled && input.value) 0 else original
}
