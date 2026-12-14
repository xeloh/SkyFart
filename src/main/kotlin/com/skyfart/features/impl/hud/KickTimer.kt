package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import com.skyfart.utils.SuccessSound
import net.minecraft.ChatFormatting
import kotlin.math.ceil

/**
 * After Hypixel refuses or kicks you from SkyBlock, shows a 60 second countdown (`1:00` to `0:00`) until joining
 * again is allowed, as a movable HUD element (`/sf hud`).
 */
object KickTimer : Module(
    name = "SkyBlock Kick Timer",
    category = Category.HUD,
    description = "Counts down the 60 second wait after being kicked from SkyBlock.",
) {
    private const val COOLDOWN_MS = 60_000L

    /** Chat messages that start the cooldown. */
    private val TRIGGERS = listOf(
        "You were kicked while joining that server!",
        "There was a problem joining SkyBlock, try again in a moment!",
        "A kick occurred in your connection, so you were put in the SkyBlock lobby!",
    )

    private val chatNotice by BooleanSetting("Ready Message", true, desc = "Prints a chat message when the wait is over.")
    private val rejoinSound by BooleanSetting("Rejoin Sound", true, desc = "Plays the Etherwarp sound when the countdown reaches 0:00.")

    /** When the cooldown ends, in [System.currentTimeMillis] time; 0 when no countdown is running. */
    var endsAt = 0L
        private set

    private val hud by TextHUD("Kick Timer", "Time until you can join SkyBlock again.", toggleable = false, x = 0.45f, y = 0.30f, example = { text(COOLDOWN_MS) }) {
        if (endsAt == 0L) return@TextHUD null
        val left = endsAt - System.currentTimeMillis()
        if (left <= -2000L) {
            endsAt = 0L
            return@TextHUD null
        }
        text(left.coerceAtLeast(0L))
    }

    init {
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay) onChat(message.string)
        }
    }

    /** Starts the countdown if [message] is one of Hypixel's SkyBlock kick messages. */
    fun onChat(message: String) {
        if (!enabled) return
        val plain = ChatFormatting.stripFormatting(message)?.trim() ?: return
        if (TRIGGERS.none { plain.contains(it) }) return
        endsAt = System.currentTimeMillis() + COOLDOWN_MS
        scheduleNotice(endsAt)
    }

    private fun scheduleNotice(at: Long) {
        Thread.ofVirtual().start {
            Thread.sleep((at - System.currentTimeMillis()).coerceAtLeast(0L))
            mc.execute {
                if (endsAt != at || !enabled) return@execute
                if (chatNotice) com.skyfart.utils.modMessage("§7You can join §fSkyBlock§7 again.")
                if (rejoinSound) SuccessSound.play()
            }
        }
    }

    /** `m:ss`, rounding up so the countdown starts at `1:00` and reaches `0:00` when the wait is over. */
    fun format(millis: Long): String {
        val seconds = ceil(millis / 1000.0).toInt()
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    private fun text(millis: Long) = "§7SkyBlock Cooldown: §f${format(millis)}"
}
