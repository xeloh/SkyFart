/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.kuudraT5SplitsGroup
import com.skyfart.utils.skyblock.SplitRow
import com.skyfart.utils.skyblock.SplitsManager.currentRows
import com.skyfart.utils.skyblock.KuudraUtils

object KuudraSplits : Module(
    name = "Kuudra Splits",
    category = Category.KUUDRA,
    description = "Times each phase of a Kuudra run and keeps your best times per tier (T1 to T5)."
) {
    override val legacySettings get() = mapOf("Show 0 splits" to "Show Empty Splits")

    private val timeWidth: Int get() = 75 + if (showTickTime) 20 else -20

    private val hud by HUD("Kuudra Splits HUD", "Shows timers for each split.", example = {
        val labelWidth = kuudraT5SplitsGroup.maxOf { getStringWidth("${it.name}:") }
        val timeExample = "59m 59s" + if (showTickTime) " §8(§759.9§8)" else ""
        val totalWidth = labelWidth + 4 + timeWidth + 2

        kuudraT5SplitsGroup.forEachIndexed { i, split ->
            if (fixedWidth) {
                text("${split.name}:", 0, i * 9, Colors.WHITE)
                text(timeExample, totalWidth - getStringWidth(timeExample) - 2, i * 9, Colors.WHITE)
            } else text("${split.name}: $timeExample", 0, i * 9, Colors.WHITE)
        }
        totalWidth to 9 * kuudraT5SplitsGroup.size
    }) {
        if (!KuudraUtils.inKuudra) return@HUD
        val rows = currentRows()
        if (rows.isEmpty()) return@HUD
        val segments = rows.dropLast(1)

        val labelWidth = segments.maxOfOrNull { getStringWidth(it.name) } ?: 0

        val displayRows = mutableListOf<SplitRow>()
        segments.forEach { row ->
            displayRows.add(row)
        }

        var y = 0
        displayRows.forEach { row ->
            if (row.time == 0L && !showEmpty) return@forEach
            val time = formatTime(row.time)
            text(row.name, 0, y, Colors.WHITE)

            val displayText = if (showTickTime) "$time §8(§7${(row.tickTime / 20f).toFixed()}§8)" else time

            val timeX = if (fixedWidth) labelWidth + 4 + timeWidth - getStringWidth(displayText)
            else labelWidth + 4

            text(displayText, timeX, y, Colors.WHITE)
            y += 9
        }
    }

    private val fixedWidth by BooleanSetting("Fixed Width", true, desc = "Always use a fixed HUD width, right-aligning the times.")
    private val showEmpty by BooleanSetting("Show Empty Splits", false, desc = "Also lists the phases that have not started yet, at 0.00s.")
    private val showTickTime by BooleanSetting("Show Tick Time", true, desc = "Show tick-based time alongside real time.")

    /** Best times per tier (T1-T5), kept on this computer. */
    val personalBests = (1..5).map { PersonalBest(this, "KuudraT$it") }

    /** Under which the fastest own supply is saved in [personalBests]. */
    const val SUPPLY = "Supply"

    private val resetPBs by ActionSetting("Reset Personal Bests", desc = "Forgets all best times.") {
        personalBests.forEach { it.reset() }
        modMessage("§aPersonal bests reset.")
    }
}
