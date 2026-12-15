package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Small chat improvements in one module with sections: a transparent background ([TransparentChat]), stacked
 * duplicates ([CompactChat]) and click to copy ([CopyChat]). Each part has its own switches; this module turns them
 * all on or off.
 */
object ChatTweaks : Module(
    name = "Chat Tweaks",
    category = Category.CHAT,
    description = "Transparent chat, stacked duplicate messages and click to copy; each in its own section.",
) {
    override val legacyNames: List<String> get() = listOf("Transparent Chat", "Compact Chat", "Copy Chat")
    override val legacySwitches: Map<String, String> get() = mapOf("Compact Chat" to "Stack Duplicates", "Copy Chat" to "Click to Copy")

    override val legacySettings: Map<String, String> get() = mapOf("Transparent Background" to "Clear Background", "Transparent Input" to "Clear Input Box")

    init {
        registerSetting(SectionSetting("Transparency"))
        TransparentChat.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Compact Chat"))
        CompactChat.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Copy Chat"))
        CopyChat.settings.forEach(::registerSetting)
    }

    override fun onDisable() = CompactChat.clear()
}
