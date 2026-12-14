package com.skyfart.features.impl.chat

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.ChatComponentAccessor
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.Component

/**
 * Stacks a repeated chat message onto its earlier copy: the old line is removed and the new one gets a grey `(xN)`.
 *
 * Hooks (`ChatComponentMixin`): [onAddMessage] rewrites the incoming text, [onMessageQueued] removes the old copy
 * once vanilla has queued the new message.
 */
object CompactChat : Module(
    name = "Compact Chat",
    category = Category.CHAT,
    description = "Stacks duplicate chat messages into a single line with an (xN) counter.",
) {
    private val consecutiveOnly by BooleanSetting("Consecutive Only", false, desc = "Only stacks a message when it repeats the newest message in chat.")
    private val timeWindow by NumberSetting("Time Window", 60, 1..600, 1, desc = "How long after the last copy a duplicate is still stacked.", unit = "s")

    private class Stack(val message: GuiMessage, val count: Int, val time: Long)
    private class Pending(val key: String, val count: Int, val previous: GuiMessage?)

    private const val MAX_TRACKED = 256
    private val stacks = LinkedHashMap<String, Stack>()
    private var pending: Pending? = null

    /** Matches the counter this module appends, so copied text can be cleaned. */
    val COUNTER_SUFFIX = Regex(""" \(x\d+\)$""")

    @JvmStatic
    fun onAddMessage(chat: ChatComponent, contents: Component): Component {
        pending = null
        if (!enabled) return contents
        val key = ChatFormatting.stripFormatting(contents.string)?.trim().orEmpty()
        if (key.isEmpty()) return contents

        val messages = (chat as ChatComponentAccessor).skyfartAllMessages
        val now = System.currentTimeMillis()
        val previous = stacks[key]?.takeIf { stack ->
            now - stack.time <= timeWindow * 1000L &&
                if (consecutiveOnly) messages.firstOrNull() === stack.message else messages.any { it === stack.message }
        }
        val count = (previous?.count ?: 0) + 1
        pending = Pending(key, count, previous?.message)
        return if (count > 1) contents.copy().append(Component.literal(" (x$count)").withStyle(ChatFormatting.GRAY)) else contents
    }

    @JvmStatic
    fun onMessageQueued(chat: ChatComponent, message: GuiMessage) {
        val stack = pending ?: return
        pending = null
        stack.previous?.let { old ->
            val accessor = chat as ChatComponentAccessor
            accessor.skyfartAllMessages.removeIf { it === old }
            accessor.skyfartTrimmedMessages.removeIf { it.parent() === old }
        }
        stacks.remove(stack.key)
        stacks[stack.key] = Stack(message, stack.count, System.currentTimeMillis())
        if (stacks.size > MAX_TRACKED) stacks.remove(stacks.keys.first())
    }

    override fun onDisable() {
        stacks.clear()
        pending = null
    }
}
