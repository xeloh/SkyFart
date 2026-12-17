/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.SkyFart.mc
import com.skyfart.dev.MockMenus
import com.skyfart.dev.MockMenus.Mock
import com.skyfart.utils.hasGlint
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ItemLore
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Practice terminals (`/sf terminals`): random boards in the same chest menus as on Hypixel, a start menu with your best
 * times, and a pretended ping. They are [MockMenus], so no click on them can reach a server, and they open on one too.
 */
object TerminalSimulator {

    private val letters = listOf("A", "B", "C", "G", "D", "M", "N", "R", "S", "T", "W")
    private val rubixColors = listOf(DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.BLUE, DyeColor.RED)

    private var letter = "C"
    private var color = DyeColor.RED

    /** Slots already clicked in Starts With and Select All; some items glint from the start. */
    private val selected: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    private val allItems by lazy { BuiltInRegistries.ITEM.filter { it != Items.AIR && !BuiltInRegistries.ITEM.getKey(it).path.contains("pane") } }

    /** Opens the start menu. */
    fun open() = MockMenus.open(Mock.SIMULATOR)

    /** Before every new board. Without [random] the letter and the color are always the same. */
    internal fun roll(random: Boolean) {
        letter = if (random) letters.random() else "C"
        color = if (random) DyeColor.entries.random() else DyeColor.RED
        selected.clear()
    }

    internal fun title(mock: Mock): String = when (mock) {
        Mock.STARTS_WITH -> "What starts with: '$letter'?"
        Mock.SELECT -> "Select all the ${color.name.replace("LIGHT_GRAY", "SILVER").replace('_', ' ')} items!"
        else -> mock.plainTitle
    }

    // --- boards

    /** A new board for every terminal but Melody, whose note moves ([MockMenus]). */
    internal fun board(mock: Mock): Map<Int, ItemStack> = when (mock) {
        Mock.PANES -> TerminalTypes.PANES.slots.associateWith { pane(if (Math.random() > 0.75) DyeColor.LIME else DyeColor.RED) }
        Mock.RUBIX -> TerminalTypes.RUBIX.slots.associateWith { pane(rubixColors.random()) }
        Mock.NUMBERS -> TerminalTypes.NUMBERS.slots.zip((1..TerminalTypes.NUMBERS.slots.size).shuffled()).associate { (slot, number) -> slot to pane(DyeColor.RED, number, "§a$number") }
        Mock.STARTS_WITH -> {
            val (right, wrong) = allItems.partition { startsRight(ItemStack(it)) }
            mixed(TerminalTypes.STARTS_WITH.slots, 0.3, { right.random() }) { wrong.random() }
        }
        Mock.SELECT -> mixed(TerminalTypes.SELECT.slots, 0.25, { itemsOf(color).random() }) { itemsOf(DyeColor.entries.filter { it != color }.random()).random() }
        else -> emptyMap()
    }

    /** At least one [right] item, the others with this [chance]. */
    private fun mixed(slots: Set<Int>, chance: Double, right: () -> Item, wrong: () -> Item): Map<Int, ItemStack> {
        val guaranteed = slots.random()
        return slots.associateWith { ItemStack(if (it == guaranteed || Math.random() < chance) right() else wrong()) }
    }

    private fun startsRight(item: ItemStack) = item.hoverName.string.startsWith(letter, true)

    private fun itemsOf(color: DyeColor): List<Item> {
        fun item(name: String) = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft", "${color.name.lowercase()}_$name"))
        return listOf(
            item("stained_glass"), item("wool"), item("concrete"),
            when (color) {
                DyeColor.WHITE -> Items.BONE_MEAL
                DyeColor.BLUE -> Items.LAPIS_LAZULI
                DyeColor.BLACK -> Items.INK_SAC
                DyeColor.BROWN -> Items.COCOA_BEANS
                else -> item("dye")
            },
        )
    }

    /** What the server puts into [slot] after a click on it, or null if it ignores the click. */
    internal fun answer(mock: Mock, items: (Int) -> ItemStack, slot: Int, button: Int): ItemStack? {
        val slots = type(mock)?.slots ?: return null
        if (slot !in slots) return null
        val item = items(slot)
        return when (mock) {
            Mock.PANES -> pane(if (item.item == paneItem(DyeColor.RED)) DyeColor.LIME else DyeColor.RED)
            Mock.NUMBERS -> {
                val next = slots.filter { items(it).item == paneItem(DyeColor.RED) }.minByOrNull { items(it).count }
                if (slot == next) pane(DyeColor.LIME, item.count, "§a${item.count}") else null
            }
            Mock.RUBIX -> pane(rubixColors[(rubixColors.indexOfFirst { paneItem(it) == item.item } + if (button == 1) -1 else 1).mod(rubixColors.size)])
            Mock.STARTS_WITH, Mock.SELECT ->
                if (isRight(mock, item) && selected.add(slot)) item.copy().apply { set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) } else null
            else -> null
        }
    }

    private fun isRight(mock: Mock, item: ItemStack) = if (mock == Mock.STARTS_WITH) startsRight(item) else item.item in itemsOf(color)

    internal fun isDone(mock: Mock, items: (Int) -> ItemStack): Boolean {
        val slots = type(mock)?.slots ?: return false
        return when (mock) {
            Mock.PANES, Mock.NUMBERS -> slots.none { items(it).item == paneItem(DyeColor.RED) }
            Mock.RUBIX -> slots.map { items(it).item }.distinct().size == 1
            Mock.STARTS_WITH, Mock.SELECT -> slots.none { it !in selected && isRight(mock, items(it)) }
            else -> false
        }
    }

    /** Says why a click did nothing. */
    internal fun ignored(mock: Mock, item: ItemStack) {
        if (mock != Mock.STARTS_WITH && mock != Mock.SELECT || item.item == paneItem(DyeColor.BLACK)) return
        when {
            isRight(mock, item) && item.hasGlint() -> modMessage("§cAlready selected!")
            mock == Mock.STARTS_WITH -> modMessage("§cThat item does not start with '$letter'!")
            else -> modMessage("§cThat item is not ${color.name.lowercase().replace('_', ' ')}!")
        }
    }

    internal fun clickSound() = mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1f))

    /** A practice terminal is solved: notes the time and goes back to the start menu. */
    internal fun complete(mock: Mock, millis: Long) {
        TerminalSolver.simulatorPBs.time(mock.id, millis / 1000f, message = "§a${mock.label} §7simulated in §6")
        open()
    }

    // --- the start menu

    private val buttons = mapOf(
        10 to (Mock.PANES to DyeColor.LIME), 11 to (Mock.RUBIX to DyeColor.RED), 12 to (Mock.NUMBERS to DyeColor.CYAN),
        14 to (Mock.STARTS_WITH to DyeColor.PINK), 15 to (Mock.SELECT to DyeColor.BROWN), 16 to (Mock.MELODY to DyeColor.PURPLE),
    )
    private const val RESET = 4
    private const val RANDOM = 13
    private const val PING = 22
    private var resetAsked = 0L

    internal fun startMenu(): Map<Int, ItemStack> = buttons.mapValues { (_, button) ->
        val (mock, dye) = button
        val best = TerminalSolver.simulatorPBs.get(mock.id)
        named(Items.DYE.pick(dye), "§f${mock.label}", if (best == null) "§7No best time yet" else "§7Best time: §f${"%.2f".format(Locale.ROOT, best)}s")
    } + mapOf(
        RESET to named(Items.DYE.pick(DyeColor.BLACK), "§cReset Best Times"),
        RANDOM to named(Items.DYE.pick(DyeColor.WHITE), "§fRandom", "§7Any terminal but Melody"),
        PING to named(Items.CLOCK, "§fPing: ${TerminalSolver.simulatorPing}ms", "§7Left-click: +50ms, right-click: -50ms"),
    )

    /** A click in the start menu. */
    internal fun pick(slot: Int, button: Int) {
        when (slot) {
            RESET -> if (System.currentTimeMillis() - resetAsked > 3000) {
                resetAsked = System.currentTimeMillis()
                modMessage("Click again to reset your best times in the simulator.")
            } else {
                resetAsked = 0
                TerminalSolver.simulatorPBs.reset()
                modMessage("Best times in the simulator reset.")
                MockMenus.refresh()
            }
            RANDOM -> MockMenus.open(buttons.values.map { it.first }.filter { it != Mock.MELODY }.random(), practice = true)
            PING -> {
                TerminalSolver.simulatorPing = (TerminalSolver.simulatorPing + if (button == 1) -50 else 50).coerceIn(0, 500)
                MockMenus.refresh()
            }
            else -> buttons[slot]?.let { (mock, _) -> MockMenus.open(mock, practice = true) }
        }
    }

    // --- items

    private fun type(mock: Mock): TerminalTypes? = when (mock) {
        Mock.PANES -> TerminalTypes.PANES
        Mock.RUBIX -> TerminalTypes.RUBIX
        Mock.NUMBERS -> TerminalTypes.NUMBERS
        Mock.STARTS_WITH -> TerminalTypes.STARTS_WITH
        Mock.SELECT -> TerminalTypes.SELECT
        else -> null
    }

    private fun paneItem(color: DyeColor): Item = Items.STAINED_GLASS_PANE.pick(color)

    private fun pane(color: DyeColor, count: Int = 1, name: String = " ") = ItemStack(paneItem(color), count).apply { set(DataComponents.CUSTOM_NAME, Component.literal(name)) }

    private fun named(item: Item, name: String, vararg lore: String) = ItemStack(item).apply {
        set(DataComponents.CUSTOM_NAME, Component.literal(name))
        if (lore.isNotEmpty()) set(DataComponents.LORE, ItemLore(lore.map { Component.literal(it) }))
    }
}
