/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

class NumbersHandler: TerminalHandler(TerminalTypes.NUMBERS) {

    override fun fits(slotIndex: Int, stack: ItemStack): Boolean =
        (slotIndex in type.slots) == (stack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.RED) || stack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.LIME)) && (slotIndex !in type.slots || stack.count in 1..type.slots.size)

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> {
        val redPane = Items.STAINED_GLASS_PANE.pick(DyeColor.RED)
        return items.mapIndexedNotNull { index, stack ->
            if (stack.item == redPane) index else null
        }.sortedBy { items[it].count }
    }

    override fun isRight(slotIndex: Int, button: Int, left: List<Int>): Boolean = slotIndex == left.firstOrNull()

    override fun renderSlot(slotIndex: Int): Pair<Color, String?> {
        return when (solution.indexOf(slotIndex)) {
            0 -> TerminalSolver.numbers1Color
            1 -> TerminalSolver.numbers2Color
            2 -> TerminalSolver.numbers3Color
            3 -> TerminalSolver.numbers4Color
            else -> Colors.TRANSPARENT
        } to items[slotIndex].count.toString()
    }
}
