package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.skyfart.features.impl.dungeon.DungeonSplits
import com.skyfart.features.impl.dungeon.boss.KingRelics
import com.skyfart.features.impl.dungeon.boss.MaxorCrystals
import com.skyfart.features.impl.dungeon.boss.TerminalTimes
import com.skyfart.features.impl.dungeon.boss.WitherDragons
import com.skyfart.features.impl.dungeon.puzzlesolvers.PuzzleSolvers
import com.skyfart.features.impl.kuudra.KuudraSplits
import com.skyfart.features.impl.kuudra.KuudraTracker
import com.skyfart.utils.PersonalBest
import com.skyfart.utils.formatTime
import com.skyfart.utils.modMessage
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.skyblock.SplitsManager
import com.skyfart.utils.skyblock.dungeon.Floor
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import com.skyfart.utils.skyblock.kuudraSplitsGroup
import com.skyfart.utils.skyblock.kuudraT5SplitsGroup
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * `/pb`, `/pbdungeons [floor]` and `/pbkuudra [tier]` (also after `/sf`): your best times, as saved on this computer, as
 * lines in your own chat. Nothing is sent or looked up.
 */
object PersonalBestCommands {
    val NAMES = listOf("pb", "pbdungeons", "pbkuudra")

    private val FLOORS = Floor.entries.map { it.name.lowercase() }
    private val TIERS = (1..5).map { "t$it" }
    private val TIER_NAMES = listOf("Basic", "Hot", "Burning", "Fiery", "Infernal")

    /** What the last split, which is saved as "Cleared", is on each floor. */
    private val LAST_PHASE = listOf("", "Bonzo", "Scarf", "Professor (Phase 2)", "Thorn", "Livid", "Sadan", "Dragons")

    private val TERMINALS = linkedMapOf(
        TerminalTypes.PANES to "Correct All Panes", TerminalTypes.NUMBERS to "Click in Order", TerminalTypes.RUBIX to "Rubix",
        TerminalTypes.STARTS_WITH to "Starts With", TerminalTypes.SELECT to "Select All", TerminalTypes.MELODY to "Melody",
    )

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        for ((name, options) in listOf("pb" to emptyList(), "pbdungeons" to FLOORS, "pbkuudra" to TIERS)) {
            val command = literal(name).executes {
                run(name, null)
                1
            }
            if (options.isNotEmpty()) command.then(argument("which", StringArgumentType.word())
                .suggests { _, builder -> SharedSuggestionProvider.suggest(options, builder) }
                .executes {
                    run(name, StringArgumentType.getString(it, "which"))
                    1
                })
            dispatcher.register(command)
        }
    }

    fun run(name: String, which: String?) = when (name) {
        "pbdungeons" -> dungeons(which)
        "pbkuudra" -> kuudra(which)
        else -> {
            modMessage("§d§lPersonal Bests §8(click one to type it)")
            line(" §f/pbdungeons §7[floor] §8- dungeon splits, terminals, puzzles and boss times", "/pbdungeons ")
            line(" §f/pbkuudra §7[tier] §8- Kuudra splits, fastest supply and profit", "/pbkuudra ")
        }
    }

    // --- dungeons

    private fun dungeons(which: String?) {
        if (which != null) {
            val floor = Floor.entries.find { it.name.equals(which, true) }
                ?: return modMessage("§cNo floor \"$which\". §7Use f1 to f7, m1 to m7 or e, for example §f/pbdungeons f7§7.")
            modMessage("§d§lDungeon Personal Bests §8- §${color(floor)}§l${floor.name}")
            rows(floor).forEach(::row)
            if (floor.floorNumber == 7) boss(master = floor.isMM)
            return
        }
        modMessage("§d§lDungeon Personal Bests §8(click a floor for its full list)")
        val floors = Floor.entries.filter { floor -> rows(floor).any { it.second != null } }
        for (floor in floors) overview("§${color(floor)}§l${floor.name}", rows(floor), "/pbdungeons ${floor.name.lowercase()}")
        if (floors.isEmpty()) line(" §7No runs yet. The times are saved when you play a floor from its start.")
        boss(master = true)
        section("Puzzles", PuzzleSolvers.puzzlePBs.times.toList().sortedBy { it.first }, "§7No puzzles yet (timed by Puzzle Solvers).")
    }

    /** The label and best time of every split of [floor], "Total Run" last. */
    private fun rows(floor: Floor): List<Pair<String, Float?>> {
        val best = DungeonSplits.personalBests[floor.ordinal]
        val rows = SplitsManager.splitsOf(floor).map { split ->
            val color = split.name.take(2)
            when (val name = split.name.noControlCodes) {
                "Portal Entry" -> "${color}Portal"
                "Cleared" -> color + LAST_PHASE[floor.floorNumber]
                "Total" -> TOTAL
                else -> color + name
            } to best.get(split.name)
        }
        if (floor == Floor.E) return rows
        return rows.take(3) + (SplitsManager.BOSS_ENTRY to best.get(SplitsManager.BOSS_ENTRY)) + rows.drop(3)
    }

    /** Terminals and the other times of floor 7, with those only Master Mode has if [master]. */
    private fun boss(master: Boolean) {
        section("Terminals", TERMINALS.map { (type, label) -> "§a$label" to TerminalTimes.terminalPBs.get(type.name) })
        section("Maxor", listOf("§bCrystal placed" to MaxorCrystals.best.get("Crystal")), "")
        if (!master) return
        section("Relics placed", KingRelics.relicPBs.times.toList().sortedBy { it.first }, "")
        section("Dragons killed", WitherDragons.dragonPBs.times.toList().sortedBy { it.first }, "")
    }

    // --- Kuudra

    private fun kuudra(which: String?) {
        if (which != null) {
            val tier = which.lowercase().removePrefix("t").toIntOrNull()?.takeIf { it in 1..5 }
                ?: return modMessage("§cNo tier \"$which\". §7Use t1 to t5, for example §f/pbkuudra t5§7.")
            modMessage("§d§lKuudra Personal Bests §8- §cT$tier §7${TIER_NAMES[tier - 1]}")
            return rows(tier).forEach(::row)
        }
        modMessage("§d§lKuudra Personal Bests §8(click a tier for its full list)")
        val tiers = (1..5).filter { tier -> rows(tier).any { it.second != null } }
        for (tier in tiers) overview("§c§lT$tier", rows(tier), "/pbkuudra t$tier")
        if (tiers.isEmpty()) line(" §7No runs yet. The times are saved when you play a tier from its start.")

        val totals = KuudraTracker.totals()
        val chests = totals.free + totals.paid
        if (chests == 0) return line(" §6§lProfit Tracker §7No chests yet (counted by Kuudra Profit Tracker).")
        val profit = totals.profit?.let { "§7Profit ${coins(it)}§7, ${coins(it / chests)} §7per chest" } ?: "§7Prices are loading, run this again in a moment"
        line(" §6§lProfit Tracker §7Chests §f${totals.paid} §7paid, §f${totals.free} §7free §8| $profit")
    }

    /** The label and best time of every phase of [tier], "Total Run" last. */
    private fun rows(tier: Int): List<Pair<String, Float?>> {
        val best: PersonalBest = KuudraSplits.personalBests[tier - 1]
        val rows = (if (tier == 5) kuudraT5SplitsGroup else kuudraSplitsGroup).map { split ->
            when (split.name.noControlCodes) {
                "Stun" -> if (tier == 5) split.name else "§cStun & DPS" // below T5 nothing tells the two apart
                "Cleared" -> "§4Kill"
                "Total" -> TOTAL
                else -> split.name
            } to best.get(split.name)
        }
        return listOf("§aFastest Supply" to best.get(KuudraSplits.SUPPLY)) + rows
    }

    private fun coins(value: Double) = (if (value < 0) "§c-" else "§6") + PriceService.formatCoins(abs(value))

    // --- lines

    private const val TOTAL = "§6§lTotal Run"

    private fun color(floor: Floor) = if (floor.isMM) 'c' else 'a'

    private fun time(seconds: Float) = "§f${formatTime((seconds * 1000.0).roundToLong())}"

    private fun row(row: Pair<String, Float?>) = line(" ${row.first}§r§7: ${row.second?.let(::time) ?: "§8-"}")

    private fun joined(rows: List<Pair<String, Float?>>) = rows.joinToString(" §8| ") { (label, best) -> "§7$label §r${best?.let(::time) ?: "§8-"}" }

    /** The total of [rows] and every other time there is, in one message that runs [command] when clicked. */
    private fun overview(title: String, rows: List<Pair<String, Float?>>, command: String) {
        val total = rows.last().second?.let(::time) ?: "§8-"
        val phases = rows.dropLast(1).filter { it.second != null }
        line(" $title §7Total $total" + if (phases.isEmpty()) "" else " §8| ${joined(phases)}", command)
    }

    /** One line of times; [empty] is said when there are none, or nothing at all if it is empty. */
    private fun section(title: String, rows: List<Pair<String, Float?>>, empty: String = "§7None yet.") {
        val times = if (rows.any { it.second != null }) joined(rows) else empty
        if (times.isNotEmpty()) line(" §6§l$title §r$times")
    }

    private fun line(text: String, command: String? = null) {
        val component = Component.literal(text)
        if (command != null) component.withStyle { style ->
            style.withClickEvent(ClickEvent.SuggestCommand(command)).withHoverEvent(HoverEvent.ShowText(Component.literal("Click to type §f$command")))
        }
        modMessage(component, "")
    }
}
