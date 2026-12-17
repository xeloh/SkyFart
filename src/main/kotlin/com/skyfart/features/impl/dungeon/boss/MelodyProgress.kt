/*
 * Adapted from Odin's Melody Message (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 * The party messages and the websocket are left out: it shows your own progress and what teammates write in party chat.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.SetSlotEvent
import com.skyfart.events.TerminalEvent
import com.skyfart.events.core.EventPriority
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors
import com.skyfart.utils.alert
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalUtils
import net.minecraft.client.gui.GuiGraphicsExtractor

object MelodyProgress : Module(
    name = "Melody Progress Alert",
    category = Category.DUNGEONS,
    description = "F7/M7: shows how far you are in the Melody terminal and alerts you when a teammate reports theirs."
) {
    private val ownAlert by BooleanSetting("Own Progress", true, desc = "Tells you (only you) when you finish a row.")
    private val teamAlert by BooleanSetting("Teammate Alert", true, desc = "Title when a teammate writes their Melody progress in party chat.")
    private val hud by HUD("Melody HUD", "Your row, the moving note and the column to hit.", example = {
        drawMelody(2, 1, 3)
        getStringWidth("■") * 5 + 2 + getStringWidth("4") to mc.font.lineHeight
    }) {
        if (row > 0) drawMelody(row, purple, pane)
    }

    private val partyRegex = Regex("^Party > (?:\\[[^]]+] )?(\\w{1,16})[^:]*: .*?[Mm]elody.*?(\\d{1,3}%|\\d/\\d).*$")
    private val rowsDone = mapOf(2 to "33%", 3 to "67%")

    private var row = 0
    private var purple = 0
    private var pane = 0

    init {
        on<TerminalEvent.Open> { row = 0 }
        on<TerminalEvent.Close> { row = 0 }
        on<LevelEvent.Load> { row = 0 }

        on<SetSlotEvent>(EventPriority.LOW) {
            val terminal = TerminalUtils.currentTerm?.takeIf { it.type == TerminalTypes.MELODY } ?: return@on
            val greenPane = terminal.solution.getOrNull(0)?.takeIf { it >= 0 } ?: return@on
            val magentaPane = terminal.solution.getOrNull(1)?.takeIf { it >= 0 } ?: return@on
            val newRow = greenPane / 9
            if (newRow != row && row != 0 && ownAlert) rowsDone[newRow]?.let { modMessage("§dMelody §f$it") }
            row = newRow
            purple = magentaPane % 9 - 1
            pane = greenPane % 9 - 1
        }

        on<MessageEvent.Chat> {
            if (!teamAlert || !DungeonUtils.inDungeons) return@on
            val (name, progress) = partyRegex.find(message)?.destructured ?: return@on
            if (name != mc.player?.gameProfile?.name) alert("§d$name §fMelody $progress")
        }
    }

    private fun GuiGraphicsExtractor.drawMelody(row: Int, purple: Int, pane: Int) {
        val width = getStringWidth("■")
        repeat(5) {
            val color = when (it) {
                pane -> "§a"
                purple -> "§d"
                else -> "§f"
            }
            text("$color■", width * it, 0, Colors.WHITE)
        }
        text("$row", width * 5 + 2, 0, Colors.WHITE)
    }
}
