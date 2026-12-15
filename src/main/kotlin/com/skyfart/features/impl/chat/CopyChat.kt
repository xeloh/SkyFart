package com.skyfart.features.impl.chat

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.utils.modMessage
import net.minecraft.ChatFormatting
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.util.FormattedCharSequence
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** Part of [ChatTweaks]: copies the clean text of the chat line under the cursor (hook: `ChatScreenMixin`). */
object CopyChat {
    enum class Trigger { RIGHT_CLICK, CTRL_CLICK, BOTH }

    private val copy = BooleanSetting("Click to Copy", true, desc = "Right-click (or Ctrl + click) a chat line to copy its text without formatting.")
    private val trigger = SelectorSetting("Trigger", Trigger.RIGHT_CLICK, desc = "Which click copies a line. Ctrl + Click uses the left mouse button.")
        .withDependency { copy.value }
    private val wholeMessage = BooleanSetting("Whole Message", true, desc = "Copies the whole message instead of only the wrapped line you clicked.")
        .withDependency { copy.value }
    private val notify = BooleanSetting("Notify", true, desc = "Prints a chat message when a line is copied.")
        .withDependency { copy.value }

    /** Registered on [ChatTweaks], which saves them. */
    val settings: List<Setting<*>> = listOf(copy, trigger, wholeMessage, notify)

    /** Returns true when the click copied a line and should not be handled further. */
    @JvmStatic
    fun onClick(event: MouseButtonEvent): Boolean {
        if (!ChatTweaks.enabled || !copy.value) return false
        val right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT
        val ctrlLeft = event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.hasControlDown()
        val triggered = when (trigger.value) {
            Trigger.RIGHT_CLICK -> right
            Trigger.CTRL_CLICK -> ctrlLeft
            Trigger.BOTH -> right || ctrlLeft
        }
        if (!triggered) return false

        val line = lineAt(event.x(), event.y()) ?: return false
        val raw = if (wholeMessage.value) line.parent().content().string else line.content().plainText()
        val text = ChatFormatting.stripFormatting(raw)?.replace(CompactChat.COUNTER_SUFFIX, "")?.trimEnd() ?: return false
        if (text.isEmpty()) return false

        mc.keyboardHandler.clipboard = text
        if (notify.value) modMessage("§7Copied message to clipboard.", prefix = "§f[SkyFart] ")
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
