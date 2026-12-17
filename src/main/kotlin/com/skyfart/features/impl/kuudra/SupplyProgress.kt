/*
 * How the progress is read from the server's title is ported from IQAddons (Apache-2.0, see THIRD_PARTY_NOTICES.md).
 * Changed: written in Kotlin for SkyFart, with a bar of its own.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket

object SupplyProgress : Module(
    name = "Supply Progress",
    category = Category.KUUDRA,
    description = "A clear progress bar while you pull a supply crate out of the lava."
) {
    private val barColor by ColorSetting("Bar Color", Color(255, 255, 255), false, desc = "Color of the filled part.")
    private val showPercent by BooleanSetting("Percent", true, desc = "Writes the percentage on the bar.")
    private val hud by HUD("Supply Progress HUD", "Shown while you pick up a crate.", example = {
        drawBar(64)
        WIDTH to HEIGHT
    }) {
        if (KuudraUtils.inKuudra && System.currentTimeMillis() - updatedAt < TIMEOUT_MS) drawBar(percent)
    }

    private const val WIDTH = 120
    private const val HEIGHT = 12
    private const val TIMEOUT_MS = 2_000L

    private val progressRegex = Regex("^\\[[| ]+]\\s*(\\d+)%$")
    private val endMessages = setOf(
        "You retrieved some of Elle's supplies from the Lava!",
        "You moved and the Chest slipped out of your hands!",
    )

    @Volatile private var percent = 0
    @Volatile private var updatedAt = 0L

    init {
        onReceive<ClientboundSetTitleTextPacket> { read(text().string) }
        onReceive<ClientboundSetSubtitleTextPacket> { read(text().string) }

        on<MessageEvent.Chat> {
            if (message in endMessages || message.endsWith("dropped Elle's supplies back into the lava! Oops!")) updatedAt = 0L
        }

        on<LevelEvent.Load> { updatedAt = 0L }
    }

    private fun read(title: String) {
        percent = progressRegex.find(title.noControlCodes.trim())?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100) ?: return
        updatedAt = System.currentTimeMillis()
    }

    private fun GuiGraphicsExtractor.drawBar(percent: Int) {
        fill(0, 0, WIDTH, HEIGHT, 0xD0181818.toInt())
        fill(1, 1, 1 + (WIDTH - 2) * percent / 100, HEIGHT - 1, barColor.rgba)
        if (showPercent) {
            val label = "$percent%"
            text(label, (WIDTH - getStringWidth(label)) / 2, 2, if (percent >= 50) Color(24, 24, 24) else Colors.WHITE, percent < 50)
        }
    }
}
