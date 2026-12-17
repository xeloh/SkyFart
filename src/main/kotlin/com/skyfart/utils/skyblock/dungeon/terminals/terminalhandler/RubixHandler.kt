/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.StainedGlassPaneBlock
import kotlin.math.abs

/**
 * On Hypixel a left click turns a pane one color forward and a right click one back, in a circle of five colors. So a
 * pane at -1 is done with one right click, or with four left clicks: a left click on it is a real step, only the long
 * way. Both are counted as what they are; no click is turned into another one.
 */
class RubixHandler : TerminalHandler(TerminalTypes.RUBIX) {

    private var lockedColor: DyeColor? = null

    /** How many colors forward each pane has to go, 0 to 4, as the server showed it last. */
    private var forward: Map<Int, Int> = emptyMap()

    override fun fits(slotIndex: Int, stack: ItemStack): Boolean = (slotIndex in type.slots) == (stack.paneColor in rubixColorOrder)

    override fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int> {
        val panes = items.mapIndexedNotNull { index, stack ->
            stack.paneColor?.takeUnless { it == DyeColor.BLACK }?.let { index to it }
        }

        if (updatedIndex == LAST_PANE_SLOT && lockedColor == null)
            lockedColor = rubixColorOrder.minBy { goal -> forwardTo(goal, panes).values.sumOf { abs(signed(it)) } }

        forward = lockedColor?.let { forwardTo(it, panes) }.orEmpty()
        return forward.flatMap { (slotIndex, steps) -> List(abs(signed(steps))) { slotIndex } }
    }

    private fun forwardTo(goal: DyeColor, panes: List<Pair<Int, DyeColor>>): Map<Int, Int> =
        panes.associate { (slotIndex, color) -> slotIndex to (rubixColorOrder.indexOf(goal) - rubixColorOrder.indexOf(color)).mod(rubixColorOrder.size) }

    /** The number on a pane: left clicks, or right clicks if negative. */
    private fun signed(steps: Int): Int =
        if (steps > 2 && TerminalSolver.rubixMode != TerminalSolver.RubixMode.LEFT_CLICKS_ONLY) steps - rubixColorOrder.size else steps

    /** The number on a pane once all clicks that are on their way have arrived. */
    internal fun remaining(slotIndex: Int): Int {
        val steps = forward[slotIndex] ?: return 0
        return signed((steps + clicks.sumOf { if (it.slot != slotIndex) 0 else if (it.button == RIGHT_CLICK) 1 else -1 }).mod(rubixColorOrder.size))
    }

    override fun predict(left: MutableList<Int>, click: Click) {
        left.removeAll { it == click.slot }
        repeat(abs(remaining(click.slot))) { left += click.slot }
    }

    private val ItemStack.paneColor: DyeColor?
        get() = ((item as? BlockItem)?.block as? StainedGlassPaneBlock)?.color

    /** A left click is right on every pane that is not done yet, a right click only on negative ones. */
    override fun isRight(slotIndex: Int, button: Int, left: List<Int>): Boolean =
        remaining(slotIndex).let { it < 0 || it > 0 && button != RIGHT_CLICK }

    override fun renderSlot(slotIndex: Int): Pair<Color, String?>? {
        val clicksRequired = if (TerminalSolver.clickPrediction) remaining(slotIndex) else signed(forward[slotIndex] ?: 0)
        return when (clicksRequired) {
            0 -> return null
            1 -> TerminalSolver.rubixColor1
            2 -> TerminalSolver.rubixColor2
            -1, 4 -> TerminalSolver.oppositeRubixColor1
            else -> TerminalSolver.oppositeRubixColor2
        } to clicksRequired.toString()
    }

    private companion object {
        const val LAST_PANE_SLOT = 32
        val rubixColorOrder = listOf(DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.BLUE, DyeColor.RED)
    }
}
