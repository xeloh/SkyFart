package com.skyfart.utils

import com.skyfart.SkyFart.mc
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style

const val CHAT_PREFIX = "§8[§fSkyFart§8]§r "

/** Prints a client-side message to chat with the SkyFart prefix. */
fun modMessage(message: Any?, prefix: String = CHAT_PREFIX, chatStyle: Style? = null) {
    val text = Component.literal(prefix).append(message as? Component ?: Component.literal(message.toString()))
    chatStyle?.let { text.setStyle(it) }
    mc.execute { mc.gui.hud.chat.addClientSystemMessage(text) }
}

fun String.capitalizeFirst(): String = replaceFirstChar { it.uppercaseChar() }
