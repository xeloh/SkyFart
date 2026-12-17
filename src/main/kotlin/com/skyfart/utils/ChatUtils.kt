/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.features.impl.render.ClickGUIModule
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style

/** Details for development: goes to the log (debug level), never to the chat. */
fun devMessage(message: Any?) {
    SkyFart.logger.debug(message.toString())
}

fun getCenteredText(text: String): String {
    val strippedText = text.noControlCodes
    if (strippedText.isEmpty()) return text
    val textWidth = mc.font.width(strippedText)
    val chatWidth = ChatComponent.getWidth(mc.options.chatWidth().get())

    if (textWidth >= chatWidth) return text

    val spacesNeeded = ((chatWidth - textWidth) / 2 / 4).coerceAtLeast(0)
    return " ".repeat(spacesNeeded) + text
}

fun getChatBreak(): String {
    return ChatComponent.getWidth(mc.options.chatWidth().get()).let {
        "§9§m" + "-".repeat(it / mc.font.width("-"))
    }
}
