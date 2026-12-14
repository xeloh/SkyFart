package com.skyfart.features.impl.chat

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.utils.modMessage
import net.minecraft.ChatFormatting
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** Copies the clean text of the chat line under the cursor (hook: `ChatScreenMixin`). */
object CopyChat : Module(
    name = "Copy Chat",
    category = Category.CHAT,
    description = "Right-click (or Ctrl + click) a chat line to copy its text without formatting.",
) {
    enum class Trigger { RIGHT_CLICK, CTRL_CLICK, BOTH }
    enum class Feedback { ACTION_BAR, CHAT, NONE }

    private val trigger by SelectorSetting("Trigger", Trigger.RIGHT_CLICK, desc = "Which click copies a line. Ctrl + Click uses the left mouse button.")
    private val wholeMessage by BooleanSetting("Whole Message", true, desc = "Copies the whole message instead of only the wrapped line you clicked.")
    private val feedback by SelectorSetting("Feedback", Feedback.ACTION_BAR, desc = "How to confirm that a line was copied.")

    /** Returns true when the click copied a line and should not be handled further. */
    @JvmStatic
    fun onClick(event: MouseButtonEvent): Boolean {
        if (!enabled) return false
        val right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT
        val ctrlLeft = event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.hasControlDown()
        val triggered = when (trigger) {
            Trigger.RIGHT_CLICK -> right
            Trigger.CTRL_CLICK -> ctrlLeft
            Trigger.BOTH -> right || ctrlLeft
        }
        if (!triggered) return false

        val line = lineAt(event.x(), event.y()) ?: return false
        val raw = if (wholeMessage) line.parent().content().string else line.content().plainText()
        val text = ChatFormatting.stripFormatting(raw)?.replace(CompactChat.COUNTER_SUFFIX, "")?.trimEnd() ?: return false
        if (text.isEmpty()) return false

        mc.keyboardHandler.clipboard = text
        when (feedback) {
            Feedback.ACTION_BAR -> mc.gui.hud.setOverlayMessage(Component.literal("§fCopied chat line to clipboard"), false)
            Feedback.CHAT -> modMessage("Copied chat line to clipboard.")
            Feedback.NONE -> Unit
        }
        return true
    }

    /** Finds the visible chat line at GUI coordinates, using the same layout maths as `ChatComponent.extractRenderState`. */
    private fun lineAt(x: Double, y: Double): GuiMessage.Line? {
        val chat = mc.gui.hud.chat
        val accessor = chat as ChatComponentAccessor
        val scale = accessor.skyfartGetScale()
        val chatBottom = floor((mc.window.guiScaledHeight - 40) / scale).toInt()
        val entryHeight = (9 * (mc.options.chatLineSpacing().get() + 1.0)).toInt()
        val maxWidth = ceil(accessor.skyfartGetWidth() / scale).toInt()

        val chatX = x / scale - 4
        val chatY = y / scale
        if (chatX < -4 || chatX > maxWidth + 8 || chatY > chatBottom || entryHeight <= 0) return null

        val index = floor((chatBottom - chatY) / entryHeight).toInt()
        val lines = accessor.skyfartTrimmedMessages
        val scroll = accessor.skyfartChatScrollbarPos
        val visible = min(lines.size - scroll, chat.linesPerPage)
        if (index !in 0..<visible) return null
        return lines[index + scroll]
    }

    private fun FormattedCharSequence.plainText(): String = buildString {
        accept { _, _, codePoint -> appendCodePoint(codePoint); true }
    }
}
