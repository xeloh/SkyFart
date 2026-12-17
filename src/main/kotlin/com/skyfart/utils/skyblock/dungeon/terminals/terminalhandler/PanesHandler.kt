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

class PanesHandler: TerminalHandler(TerminalTypes.PANES) {

    override fun fits(slotIndex: Int, stack: ItemStack): Boolean =
        (slotIndex in type.slots) == (stack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.RED) || stack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.LIME))

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> =
        items.mapIndexedNotNull { index, stack ->
            if (stack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.RED)) index else null
        }

    override fun renderSlot(slotIndex: Int): Pair<Color, String?> = TerminalSolver.panesColor to null
}
