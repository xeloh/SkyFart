/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/** Three rows with a button each, and the target column marked in the rows above and below them. */
class MelodyHandler: TerminalHandler(TerminalTypes.MELODY) {

    /** The button to press right now, or null while the moving note is not in the target column. */
    private var button: Int? = null

    /** Whether the note, the target column and the active button were all found. */
    private var known = false

    /** The note is in the three rows, the column in the rows above and below them, the buttons in [TerminalTypes.slots]. */
    override fun fits(slotIndex: Int, stack: ItemStack): Boolean {
        val row = slotIndex / 9
        val column = slotIndex % 9
        return when (stack.item) {
            Items.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA) -> (row == 0 || row == ROWS + 1) && column in 1..5
            Items.STAINED_GLASS_PANE.pick(DyeColor.LIME) -> row in 1..ROWS && column in 1..5
            Items.DYED_TERRACOTTA.pick(DyeColor.LIME), Items.DYED_TERRACOTTA.pick(DyeColor.RED) -> slotIndex in type.slots
            else -> true
        }
    }

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> {
        val magentaPaneItem = Items.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA)
        val magentaPane = items.indexOfFirst { it.item == magentaPaneItem }
        val greenPane = items.indexOfLast { it.item == Items.STAINED_GLASS_PANE.pick(DyeColor.LIME) }
        val greenClay = items.indexOfLast { it.item == Items.DYED_TERRACOTTA.pick(DyeColor.LIME) }

        known = magentaPane >= 0 && greenPane >= 0 && greenClay >= 0
        button = greenClay.takeIf { known && greenPane % 9 == magentaPane % 9 }

        return buildList {
            add(greenPane)
            add(magentaPane)
            add(items.indexOfLast { it.item == magentaPaneItem }) // below the three rows

            if (greenPane % 9 == magentaPane % 9) add(greenClay)
        }
    }

    override fun isRight(slotIndex: Int, button: Int, left: List<Int>): Boolean = slotIndex == this.button

    override fun isWrong(slotIndex: Int, button: Int): Boolean = known && slotIndex != this.button

    override fun renderSlot(slotIndex: Int): Pair<Color, String?> =
        (if (items[slotIndex].item == Items.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA)) TerminalSolver.melodyColumColor else TerminalSolver.melodyPointerColor) to null

    private companion object {
        const val ROWS = 3
    }
}
