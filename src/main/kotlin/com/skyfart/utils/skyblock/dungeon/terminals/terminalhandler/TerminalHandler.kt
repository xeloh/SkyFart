/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.events.SetSlotEvent
import com.skyfart.events.TerminalEvent
import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.Color
import com.skyfart.utils.ServerStats
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * One open terminal. Hypixel takes several clicks in a row without waiting for its own answers, so the solution is
 * always what the server showed last minus the clicks that are still on their way ([clicks]).
 */
abstract class TerminalHandler(val type: TerminalTypes) {

    class Click(val slot: Int, val button: Int, val time: Long)

    /** Clicks the server has not answered yet, oldest first. */
    val clicks = ArrayList<Click>()
    val timeOpened = System.currentTimeMillis()

    /** Slots still to click; with click prediction the ones in [clicks] are already left out. */
    val solution = ArrayList<Int>()

    /**
     * The items as the server sent them. The slots of the open menu cannot be used: Minecraft moves items around in
     * them with every click until the server answers.
     */
    protected val items: MutableList<ItemStack> = MutableList(type.windowSize - 9) { ItemStack.EMPTY }

    /** Slots that were not filled yet since the window (re)opened. */
    private val unfilled = items.indices.toHashSet()

    /** Whether there has been a solution, so an empty one now means the terminal is done. */
    private var solved = false

    /**
     * The menu does not look like this terminal should: Hypixel changed it. Nothing is solved, drawn or blocked in it
     * then, so it works like without SkyFart.
     */
    var unsupported = false
        private set

    /** Called for every window of this terminal, before its items arrive. */
    fun opened(menu: AbstractContainerMenu) {
        unsupported = false
        val rows = (menu as? ChestMenu)?.rowCount
        if (rows != type.windowSize / 9) stepAside("$rows rows instead of ${type.windowSize / 9}")
    }

    private fun stepAside(reason: String) {
        if (unsupported) return
        unsupported = true
        solution.clear()
        clicks.clear()
        SkyFart.logger.warn("Unknown layout of the {} terminal: {}", type.name, reason)
        if (TerminalSolver.enabled && warned.add(type)) modMessage("§eThis terminal looks different than SkyFart knows it, so it is not solved and no click is stopped. §8(${type.name}: $reason)")
        mc.execute { mc.resizeGui() } // back to your own GUI scale
    }

    /** Whether this item can be in this slot. Not asked for the black filler, which can be anywhere. */
    protected abstract fun fits(slotIndex: Int, stack: ItemStack): Boolean

    /** The server opened the same terminal again in a new window. Its first items may be older than your last clicks. */
    fun reopened() {
        unfilled += items.indices
    }

    fun updateSlot(event: SetSlotEvent) {
        val slot = event.slotIndex
        if (unsupported || slot !in 0 until type.windowSize) return
        val filler = event.itemStack.isEmpty || event.itemStack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)
        if (!filler && !fits(slot, event.itemStack)) return stepAside("${event.itemStack.count}x ${event.itemStack.item} in slot $slot")
        if (slot !in items.indices) return
        val changed = !ItemStack.matches(items[slot], event.itemStack)
        items[slot] = event.itemStack.copy()
        val refresh = unfilled.remove(slot) || event.wholeMenu
        if (event.itemStack.item == Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)) return

        val index = clicks.indexOfFirst { it.slot == slot }
        when {
            index < 0 -> {}
            changed -> {
                answerTime = System.currentTimeMillis() - clicks[index].time
                // Answers come in order, so the server ignored the older clicks.
                clicks.subList(0, index + 1).clear()
                answered(slot)
            }
            // The same item in a refresh only says that the click is still on its way. Sent alone, it is the answer.
            !refresh || index == 0 && hidesAnswer(slot) -> {
                clicks.removeAt(index)
                answered(slot)
            }
        }
        resolve(slot)
    }

    /** Forgets clicks that were not answered in time, so their slots are shown and can be clicked again. */
    fun expireClicks() {
        val last = clicks.lastOrNull() ?: return
        val timeout = maxOf(TerminalSolver.terminalReloadThreshold.toLong(), maxOf(answerTime, ServerStats.ping ?: 0L).coerceAtMost(MAX_PING) + PING_MARGIN)
        if (System.currentTimeMillis() - last.time < timeout) return
        clicks.clear()
        resolve(-1)
    }

    private fun resolve(updatedIndex: Int) {
        val next = try {
            solve(items, updatedIndex)
        } catch (e: Exception) {
            SkyFart.logger.error("Could not solve the {} terminal", type.name, e)
            return stepAside("error")
        }
        solution.clear()
        solution.addAll(next)
        if (solution.isNotEmpty()) solved = true
        if (TerminalSolver.clickPrediction) clicks.forEach { predict(solution, it) }
    }

    /** Changes [left], the slots still to click, to what it is after [click]. */
    protected open fun predict(left: MutableList<Int>, click: Click) {
        left.remove(click.slot)
    }

    /** [items] are all slots above the last row, [updatedIndex] the one that was just set, or -1. */
    protected abstract fun solve(items: List<ItemStack>, updatedIndex: Int): List<Int>

    /** The server answered a click on this slot. */
    protected open fun answered(slotIndex: Int) {}

    /** Whether the item in this slot looks the same before and after the click. */
    protected open fun hidesAnswer(slotIndex: Int): Boolean = false

    protected abstract fun renderSlot(slotIndex: Int): Pair<Color, String?>?

    fun getSlotRendering(slotIndex: Int): Pair<Color, String?>? =
        if (slotIndex !in solution) null else renderSlot(slotIndex)

    /**
     * Notes a click the player made on this terminal, so the next one can be judged without waiting for the server.
     * The click itself is Minecraft's own; nothing is sent, changed or blocked here.
     */
    fun click(slotIndex: Int, button: Int) {
        if (unsupported || !canClick(slotIndex, button)) return

        val click = Click(slotIndex, button, System.currentTimeMillis())
        clicks += click
        if (TerminalSolver.clickPrediction) predict(solution, click)
        TerminalEvent.Click(this, slotIndex, button, solution).postAndCatch()
    }

    /** What is left to click once all [clicks] have arrived. */
    private val remaining: List<Int>
        get() = if (TerminalSolver.clickPrediction) solution else solution.toMutableList().apply { clicks.forEach { predict(this, it) } }

    /** Whether this is a right click, seen from after all clicks that are on their way. */
    fun canClick(slotIndex: Int, button: Int): Boolean = isRight(slotIndex, button, remaining)

    /** Whether this click is right when the slots in [left] are still to be clicked. */
    protected open fun isRight(slotIndex: Int, button: Int, left: List<Int>): Boolean = slotIndex in left

    /**
     * Whether this click is a misclick: a wrong slot, the wrong mouse button, or a slot that was already clicked and
     * waits for the server. Nothing is blocked while the solution is unknown, so a terminal can always be finished.
     */
    fun isMisclick(slotIndex: Int, button: Int): Boolean = !unsupported && slotIndex >= 0 && isWrong(slotIndex, button)

    protected open fun isWrong(slotIndex: Int, button: Int): Boolean = solved && !canClick(slotIndex, button)

    companion object {
        const val RIGHT_CLICK = 1

        private const val MAX_PING = 2000L
        private const val PING_MARGIN = 200L

        /** How long the server took for its last answer to a click, in ms. */
        private var answerTime = 0L

        /** Terminals with an unknown layout are only reported once. */
        private val warned = HashSet<TerminalTypes>()
    }
}
