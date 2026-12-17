/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.render.text
import com.skyfart.utils.render.textDim
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.toFixed

object FreshTools : Module(
    name = "Fresh Tools Alert",
    category = Category.KUUDRA,
    description = "Tells you when Fresh Tools is active, with the build %, and shows how long it lasts for each player.",
) {
    private val notifyFresh by BooleanSetting("Fresh Message", true, desc = "Tells you in chat (only you) when Fresh Tools starts, with the build progress.")
    private val hud by HUD("Fresh timer", "Displays how long players have fresh for.", example = {
        text("§6Player1§f: 9s", 0, 0)
        textDim("§6Player2§f: 5s", 0, mc.font.lineHeight).first to mc.font.lineHeight * 2
    }) {
        if (!KuudraUtils.inKuudra || KuudraUtils.phase != 2) return@HUD

        var yOffset = 0
        KuudraUtils.freshers.forEach { fresher ->
            val timeLeft = KuudraUtils.freshTimeLeft(fresher.value).takeIf { it > 0 } ?: return@forEach
            text("§6${fresher.key}§f: ${(timeLeft / 1000f).toFixed()}s", 0, yOffset)
            yOffset += mc.font.lineHeight
        }
    }

    private val ownFreshRegex = Regex("^Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!$")

    init {
        on<MessageEvent.Chat> {
            if (notifyFresh && KuudraUtils.inKuudra && ownFreshRegex.matches(message))
                modMessage("§a§lFRESH! §fBuild ${KuudraUtils.buildDonePercentage}%")
        }
    }
}
