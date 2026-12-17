/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.hasGlint
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

class StartsWithHandler(private val letter: String): TerminalHandler(TerminalTypes.STARTS_WITH) {

    /** Clicked items that glint either way, by slot. */
    private val done = HashMap<Int, Item>()

    private fun isDone(slotIndex: Int) = done[slotIndex] == items[slotIndex].item

    override fun hidesAnswer(slotIndex: Int) = items[slotIndex].item in alwaysGlinting

    override fun answered(slotIndex: Int) {
        if (hidesAnswer(slotIndex)) done[slotIndex] = items[slotIndex].item
    }

    override fun fits(slotIndex: Int, stack: ItemStack): Boolean = slotIndex in type.slots || !stack.hoverName.string.startsWith(letter, true)

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> =
        items.mapIndexedNotNull { index, stack ->
            if (
                index in type.slots && stack.hoverName.string.startsWith(letter, true) &&
                // Items that always glint do not show whether they are done; for all others the glint says it.
                (if (stack.item in alwaysGlinting) !isDone(index) else !stack.hasGlint())
            ) index else null
        }

    /** An always glinting item may be clicked again once the server answered: it could have ignored the first click. */
    override fun isWrong(slotIndex: Int, button: Int): Boolean =
        super.isWrong(slotIndex, button) && (slotIndex !in items.indices || !isDone(slotIndex))

    override fun renderSlot(slotIndex: Int): Pair<Color, String?> = TerminalSolver.startsWithColor to null

    private companion object {
        val alwaysGlinting = BuiltInRegistries.ITEM.filter { it.components().has(DataComponents.ENCHANTMENT_GLINT_OVERRIDE) } + Items.GOLDEN_APPLE
    }
}
