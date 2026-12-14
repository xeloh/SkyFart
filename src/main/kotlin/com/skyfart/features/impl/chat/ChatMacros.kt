package com.skyfart.features.impl.chat

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Keybind-triggered chat messages and commands. Text starting with `/` is sent as a command (and goes through
 * [CommandAliases]), anything else as a chat message. Slots are edited in the ClickGUI or with `/sf macro`.
 */
object ChatMacros : Module(
    name = "Chat Macros",
    category = Category.CHAT,
    description = "Sends a chat message or command when you press a key.",
) {
    const val MAX_SLOTS = 10

    private var slotCount: Int by NumberSetting("Slots", 3, 1..MAX_SLOTS, 1, desc = "How many macro slots to show.")

    class Slot(val key: KeybindSetting, val text: StringSetting)

    val slots: List<Slot> = (1..MAX_SLOTS).map { index ->
        val text = +StringSetting("Macro $index", "", 256, desc = "Chat message, or a command starting with /.", placeholder = "/command or message")
            .withDependency { slotCount >= index }
        val key = +KeybindSetting("Macro $index Key", InputConstants.UNKNOWN, "Sends Macro $index.")
            .withDependency { slotCount >= index }
        key.onPress { if (enabled) send(text.value) }
        Slot(key, text)
    }

    /** Sets a slot's text and shows enough slots for it to be visible in the GUI. */
    fun setSlot(index: Int, text: String) {
        slots[index - 1].text.value = text
        if (slotCount < index) slotCount = index
        config?.save()
    }

    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty()) return
        val connection = mc.player?.connection ?: return
        if (message.startsWith("/")) connection.sendCommand(message.substring(1))
        else connection.sendChat(message)
    }
}
