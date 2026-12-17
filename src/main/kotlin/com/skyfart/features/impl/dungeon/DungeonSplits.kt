/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.floor7SplitGroup
import com.skyfart.utils.skyblock.SplitRow
import com.skyfart.utils.skyblock.SplitsManager.currentRows
import com.skyfart.utils.skyblock.dungeon.DungeonUtils

object DungeonSplits : Module(
    name = "Dungeon Splits",
    category = Category.DUNGEONS,
    description = "Times each part of a dungeon run and keeps your best times per floor."
) {
    override val legacySettings get() = mapOf("Show 0 splits" to "Show Empty Splits")

    private val timeWidth: Int get() = 75 + if (showTickTime) 20 else -20

    private val hud by HUD("Dungeon Splits HUD", "Shows timers for each split.", example = {
        val labelWidth = floor7SplitGroup.maxOf { getStringWidth("${it.name}:") }
        val timeExample = "59m 59s" + if (showTickTime) " §8(§759.9§8)" else ""
        val totalWidth = labelWidth + 4 + timeWidth + 2

        floor7SplitGroup.forEachIndexed { i, split ->
            if (fixedWidth) {
                text("${split.name}:", 0, i * 9, Colors.WHITE)
                text(timeExample, totalWidth - getStringWidth(timeExample) - 2, i * 9, Colors.WHITE)
            } else text("${split.name}: $timeExample", 0, i * 9, Colors.WHITE)
        }
        totalWidth to 9 * floor7SplitGroup.size
    }) {
        if (!DungeonUtils.inDungeons) return@HUD
        val rows = currentRows()
        if (rows.isEmpty()) return@HUD
        val segments = rows.dropLast(1)

        val labelWidth = segments.maxOfOrNull { getStringWidth(it.name) } ?: 0

        val displayRows = mutableListOf<SplitRow>()
        segments.forEachIndexed { index, row ->
            displayRows.add(row)
            if (bossEntrySplit && index == 2 && rows.size > 3) {
                val bossTime = segments.take(3).sumOf { it.time }
                val bossTickTime = segments.take(3).sumOf { it.tickTime }
                displayRows.add(SplitRow("§9Boss Entry", bossTime, bossTickTime))
            }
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
    private val bossEntrySplit by BooleanSetting("Boss Entry Split", true, desc = "Adds a line with the time until the boss.")
    private val showEmpty by BooleanSetting("Show Empty Splits", false, desc = "Also lists the phases that have not started yet, at 0.00s.")
    private val showTickTime by BooleanSetting("Show Tick Time", true, desc = "Show tick-based time alongside real time.")

    /** Best times per floor (E, F1-F7, M1-M7, as in [com.skyfart.utils.skyblock.dungeon.Floor]), kept on this computer. */
    val personalBests = (listOf("E") + (1..7).map { "F$it" } + (1..7).map { "M$it" }).map { PersonalBest(this, "Dungeon$it") }

    private val resetPBs by ActionSetting("Reset Personal Bests", desc = "Forgets all best times.") {
        personalBests.forEach { it.reset() }
        modMessage("§aPersonal bests reset.")
    }
}
