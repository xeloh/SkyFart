/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.hasGlint
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

class SelectAllHandler(color: DyeColor) : TerminalHandler(TerminalTypes.SELECT) {

    private val validPrefixes = when (color) {
        DyeColor.BLACK      -> setOf("black", "ink")
        DyeColor.BLUE       -> setOf("blue", "lapis")
        DyeColor.BROWN      -> setOf("brown", "cocoa")
        DyeColor.WHITE      -> setOf("white", "bone", "wool")
        DyeColor.GREEN      -> setOf("green", "cactus")
        DyeColor.RED        -> setOf("red", "rose")
        DyeColor.YELLOW     -> setOf("yellow", "dandelion")
        DyeColor.LIGHT_GRAY -> setOf("silver", "light gray")
        else                -> setOf(color.name.lowercase().replace('_', ' '))
    }

    private fun matches(stack: ItemStack) = validPrefixes.any(stack.hoverName.string.lowercase()::startsWith)

    override fun fits(slotIndex: Int, stack: ItemStack): Boolean = slotIndex in type.slots || !matches(stack)

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> =
        items.mapIndexedNotNull { index, stack ->
            if (stack.item != Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK) && !stack.hasGlint() && matches(stack)) index else null
        }

    override fun renderSlot(slotIndex: Int): Pair<Color, String?> = TerminalSolver.selectColor to null
}
