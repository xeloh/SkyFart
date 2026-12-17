/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals

import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler.*
import net.minecraft.world.item.DyeColor

/**
 * The six terminals as Odin has them, with the changes of Hypixel's 0.27.2: ten numbers, and Melody with three rows.
 * [slots] are the ones to click; every other slot is filler, or for Melody shows the note and its column. A menu that
 * looks different is left alone, see `TerminalHandler.unsupported`.
 */
enum class TerminalTypes(
    val termName: String,
    val regex: Regex,
    val windowSize: Int,
    val slots: Set<Int>
) {
    PANES("Correct all the panes!", Regex("^Correct all the panes!$"), 45, grid(1..3, 2..6)),
    RUBIX("Change all to same color!", Regex("^Change all to same color!$"), 45, grid(1..3, 3..5)),
    NUMBERS("Click in order!", Regex("^Click in order!$"), 36, grid(1..2, 2..6)),
    STARTS_WITH("What starts with: \"*\"?", Regex("^What starts with: '(\\w)'\\?$"), 45, grid(1..3, 1..7)),
    SELECT("Select all the \"*\" items!", Regex("^Select all the ([\\w ]+) items!$"), 54, grid(1..4, 1..7)),
    MELODY("Click the button on time!", Regex("^Click the button on time!$"), 54, grid(1..3, 7..7));

    companion object {
        fun openHandler(guiName: String): TerminalHandler? = when (entries.find { it.regex.matches(guiName) }) {
            PANES -> PanesHandler()
            RUBIX -> RubixHandler()
            NUMBERS -> NumbersHandler()
            STARTS_WITH -> StartsWithHandler(STARTS_WITH.regex.find(guiName)?.groupValues?.get(1) ?: run {
                modMessage("Failed to find letter, please report this!")
                return null
            })
            SELECT -> {
                SelectAllHandler(DyeColor.entries.find {
                    it.name.replace("_", " ").equals(SELECT.regex.find(guiName)?.groupValues?.get(1)?.replace("SILVER", "LIGHT GRAY"), true)
                } ?: run {
                    modMessage("Failed to read the color of this terminal!")
                    return null
                })
            }
            MELODY -> MelodyHandler()
            null -> return null
        }
    }
}

private fun grid(rows: IntRange, columns: IntRange): Set<Int> = rows.flatMap { row -> columns.map { row * 9 + it } }.toSet()
