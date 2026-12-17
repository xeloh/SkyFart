package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.skyfart.SkyFart
import com.skyfart.clickgui.ChangelogScreen
import com.skyfart.clickgui.HudManager
import com.skyfart.features.impl.chat.ChatBloat
import com.skyfart.features.impl.chat.ChatCommands
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.inventory.InventoryButtonsScreen
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.features.impl.render.AnimationsScreen
import com.skyfart.features.impl.misc.SoundMixerScreen
import com.skyfart.features.impl.misc.Nicknames
import com.skyfart.features.impl.customize.CustomItems
import com.skyfart.features.impl.customize.CustomizeScreen
import com.skyfart.features.impl.hud.CrosshairScreen
import com.skyfart.dev.DevScreen
import com.skyfart.dev.DevTools
import com.skyfart.dev.MockMenus
import com.skyfart.dev.Simulator
import com.skyfart.dev.TestAlerts
import com.skyfart.dev.TestItems
import com.skyfart.dev.PacketMonitor
import com.skyfart.features.impl.dungeon.DungeonScreen
import com.skyfart.features.impl.kuudra.KuudraScreen
import com.skyfart.features.impl.dungeon.boss.TerminalSimulator
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.features.impl.render.ClickGUIScreen
import com.skyfart.features.impl.render.Nicknaming
import com.skyfart.utils.PlayerNames
import com.skyfart.utils.modMessage
import me.owdding.skyblockpv.SkyBlockPv
import me.owdding.skyblockpv.command.SkyBlockPlayerSuggestionProvider
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

/**
 * `/sf` (alias `/skyfart`). Every subcommand is a Brigadier literal that runs on its own ([TREE]), and those that
 * take arguments get one free-text argument below it. That text is parsed here, so wrong input (missing arguments,
 * missing quotes, an unknown subcommand) prints the exact valid format instead of a generic error. Arguments may be
 * wrapped in double quotes; `\"` inside quotes is a literal quote.
 *
 * - `/sf` opens the ClickGUI, `/sf help` lists every command
 * - `/sf pv [player]` opens the Profile Viewer (also `/pv`)
 * - `/sf gui` (or `/sf ui`) opens the settings of the menus themselves
 * - `/sf hud`, `/sf resethud`, `/sf resetgui`
 * - `/sf terminals` (or `/sf simulator`) opens the Terminal Simulator
 * - `/sf changelog` shows what changed in the latest release
 * - `/sf alias [list]`, `/sf alias [add] <name> <command>`, `/sf alias remove <name>` (a leading `/` on the name is fine)
 * - `/sf protectitem [list]`
 * - `/sf ping`, `/sf tps`, `/sf fps` (also `/ping`, `/tps`, `/fps`)
 * - `/sf bloat` opens the Chat Bloat menu
 * - `/sf animations` opens the Animations & Size menu
 * - `/sf sounds` opens the Sound Mixer, `/sf crosshair` the Custom Crosshair menu
 * - `/sf buttons` opens the Inventory Buttons editor
 * - `/sf dungeon` (or `/sf dungeons`) opens the Dungeons menu, `/sf kuudra` (or `/sf kuudras`) the Kuudra menu
 * - `/sf dev` opens the developer tools; `/sf dev location <place>`, `/sf dev menu <name>`, `/sf dev log`, `/sf dev mask`
 * - `/sf pb`, `/sf pbdungeons [floor]`, `/sf pbkuudra [tier]` (also without `/sf`) list your best times
 * - `/sf customize [reset|clear all]` opens the item customizer, or resets the held item / every item
 * - `/sf nick [list]`, `/sf nick self <nickname>`, `/sf nick <username> <nickname>`, `/sf nick remove <username|self>`
 * - `/sf cmdwhitelist [list]`, `/sf cmdwhitelist add|remove <player>`
 * - `/sf filter [add] "text"`, `/sf filter remove "text"`, `/sf filter list`, `/sf filter clear`
 */
object SkyFartCommand {

    private val USAGE = linkedMapOf(
        "help" to listOf("/sf help §8- this list"),
        "hud" to listOf("/sf hud §8- open the HUD editor"),
        "pv" to listOf("/sf pv [player] §8- SkyBlock profile of a player, or yours (also /pv)"),
        "changelog" to listOf("/sf changelog §8- what changed in the latest SkyFart release"),
        "ping" to listOf("/sf ping §8- your ping (also /ping)"),
        "tps" to listOf("/sf tps §8- the server's TPS (also /tps)"),
        "fps" to listOf("/sf fps §8- your FPS (also /fps)"),
        "pb" to listOf("/pb §8- your personal bests: where to find them"),
        "pbdungeons" to listOf("/pbdungeons [floor] §8- best dungeon splits, terminals and boss times (f1-f7, m1-m7)"),
        "pbkuudra" to listOf("/pbkuudra [tier] §8- best Kuudra splits, fastest supply and profit (t1-t5)"),
        "resethud" to listOf("/sf resethud §8- reset HUD positions"),
        "resetgui" to listOf("/sf resetgui §8- reset ClickGUI panel positions"),
        "alias" to listOf(
            "/sf alias [list]",
            "/sf alias [add] <name> <command> §8- e.g. /sf alias /b /hub",
            "/sf alias remove <name>",
        ),
        "protectitem" to listOf("/sf protectitem §8- protect/unprotect the held item (also /protectitem)", "/sf protectitem list"),
        "gui" to listOf("/sf gui §8- size, color and key of the ClickGUI, and the Profile Viewer's switch (also /sf ui)"),
        "terminals" to listOf("/sf terminals §8- practice the F7 terminals (also /sf simulator)"),
        "bloat" to listOf("/sf bloat §8- open the Chat Bloat menu"),
        "animations" to listOf("/sf animations §8- open the Animations & Size menu (also /animations)"),
        "sounds" to listOf("/sf sounds §8- open the Sound Mixer"),
        "crosshair" to listOf("/sf crosshair §8- open the Custom Crosshair menu"),
        "dungeon" to listOf("/sf dungeon §8- open the Dungeons menu (map, secrets, puzzles, bosses, terminals)"),
        "kuudra" to listOf("/sf kuudra §8- open the Kuudra menu (splits, waypoints, supplies, alerts, profit)"),
        "buttons" to listOf("/sf buttons §8- edit the command buttons around your inventory"),
        "customize" to listOf(
            "/sf customize §8- change the look of the held item (type, head, dye)",
            "/sf customize reset §8- reset the held item's look",
            "/sf customize clear all §8- reset every customized item",
        ),
        "nick" to listOf(
            "/sf nick list §8- show your nicknames",
            "/sf nick self <nickname> §8- your own nickname (& color codes work)",
            "/sf nick <username> <nickname> §8- a nickname for another player",
            "/sf nick remove <username|self>",
        ),
        "cmdwhitelist" to listOf(
            "/sf cmdwhitelist list §8- who may use your chat triggers when they are whitelist-only",
            "/sf cmdwhitelist add <player>",
            "/sf cmdwhitelist remove <player>",
        ),
        "dev" to listOf(
            "/sf dev §8- open the developer tools",
            "/sf dev location <f1-f7|m1-m7|t1-t5|garden|none> §8- pretend to be there (singleplayer only)",
            "/sf dev menu <${MockMenus.Mock.entries.joinToString("|") { it.id }}> §8- open a test menu (singleplayer only)",
            "/sf dev sim <${Simulator.Run.entries.joinToString("|") { it.id }}|next|stop> §8- pretend a whole run (singleplayer only)",
            "/sf dev alert <${TestAlerts.Alert.entries.joinToString("|") { it.id }}> §8- set off one alert (singleplayer only)",
            "/sf dev item <${TestItems.TestItem.entries.joinToString("|") { it.id }}> §8- get a test item (singleplayer only)",
            "/sf dev log §8- print what SkyFart sends to the server (on/off)",
            "/sf dev mask §8- dry run: stop what SkyFart would send and print it (on/off)",
        ),
        "filter" to listOf(
            "/sf filter [add] \"text\" §8- hide messages containing the text (toggles if it exists)",
            "/sf filter remove \"text\"",
            "/sf filter list",
            "/sf filter clear",
        ),
    )

    /** A subcommand. All of them run without anything after them; [text] ones also accept free text. */
    internal class Node(val name: String, val text: Boolean = false, vararg val children: Node)

    private val TREE = listOf(
        Node("help"), Node("changelog"), Node("hud"), Node("resethud"), Node("resetgui"),
        Node("ping"), Node("tps"), Node("fps"), Node("pb"), Node("pbdungeons", true), Node("pbkuudra", true),
        Node("gui"), Node("ui"), Node("terminals"), Node("simulator"),
        Node("bloat"), Node("animations"), Node("sounds"), Node("crosshair"), Node("buttons"),
        Node("dungeon"), Node("dungeons"), Node("kuudra"), Node("kuudras"),
        Node("dev", false, Node("location", true), Node("menu", true), Node("sim", true), Node("alert", true), Node("item", true), Node("log"), Node("mask")),
        Node("customize", false, Node("reset"), Node("clear", false, Node("all"))),
        Node("protectitem", false, Node("list")),
        Node("alias", true, Node("list"), Node("add", true), Node("remove", true)),
        Node("nick", true, Node("list"), Node("self", true), Node("remove", true)),
        Node("cmdwhitelist", false, Node("list"), Node("add", true), Node("remove", true)),
        Node("filter", true, Node("list"), Node("clear"), Node("add", true), Node("remove", true)),
    )

    /** A subcommand of an add-on. */
    internal class Extra(val node: Node, val usage: List<String>, val run: (args: List<Token>, rest: (Int) -> String) -> Unit)

    private val extras = linkedMapOf<String, Extra>()

    internal fun add(extra: Extra) {
        extras[extra.node.name] = extra
        USAGE[extra.node.name] = extra.usage
    }

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        dispatcher.register(build("sf"))
        dispatcher.register(build("skyfart"))
    }

    private fun build(name: String): LiteralArgumentBuilder<FabricClientCommandSource> =
        literal(name)
            .executes {
                SkyFart.openClickGui()
                1
            }
            .apply { (TREE + extras.values.map { it.node }).forEach { then(node(it, it.name)) } }
            .then(profileViewer())
            .then(text("command", "")) // anything else: says what is wrong and lists the commands

    /** The literal for [node] (with its subcommands), which runs [path] as soon as Enter is pressed. */
    private fun node(node: Node, path: String): LiteralArgumentBuilder<FabricClientCommandSource> =
        literal(node.name)
            .executes {
                run(path)
                1
            }
            .apply {
                node.children.forEach { then(node(it, "$path ${it.name}")) }
                if (node.text) then(text("text", "$path "))
            }

    /** Like `/pv`, with its player suggestions. */
    private fun profileViewer(): LiteralArgumentBuilder<FabricClientCommandSource> =
        literal("pv")
            .executes {
                run("pv")
                1
            }
            .then(text("player", "pv ").suggests(SkyBlockPlayerSuggestionProvider))

    private fun text(name: String, prefix: String): RequiredArgumentBuilder<FabricClientCommandSource, String> =
        argument(name, StringArgumentType.greedyString()).executes { context ->
            run(prefix + StringArgumentType.getString(context, name))
            1
        }

    // --- parsing

    internal class Token(val text: String, val quoted: Boolean, val start: Int)

    private class SyntaxError(message: String) : Exception(message)

    /** Splits [input] on spaces, keeping double-quoted parts together. */
    private fun tokenize(input: String): List<Token> {
        val tokens = ArrayList<Token>()
        var i = 0
        while (i < input.length) {
            if (input[i].isWhitespace()) {
                i++
                continue
            }
            val start = i
            if (input[i] == '"') {
                val text = StringBuilder()
                i++
                var closed = false
                while (i < input.length) {
                    val c = input[i]
                    if (c == '\\' && i + 1 < input.length && input[i + 1] == '"') {
                        text.append('"')
                        i += 2
                        continue
                    }
                    if (c == '"') {
                        closed = true
                        i++
                        break
                    }
                    text.append(c)
                    i++
                }
                if (!closed) throw SyntaxError("Missing closing quote.")
                tokens += Token(text.toString(), true, start)
            } else {
                while (i < input.length && !input[i].isWhitespace()) i++
                tokens += Token(input.substring(start, i), false, start)
            }
        }
        return tokens
    }

    internal fun usage(command: String, problem: String? = null) {
        if (problem != null) modMessage("§c$problem")
        val lines = USAGE[command] ?: return help()
        modMessage(if (lines.size == 1) "§7Usage: §f${lines[0]}" else "§7Usage:")
        if (lines.size > 1) lines.forEach { modMessage(" §f$it") }
    }

    /** Commands that open a menu, listed first in the help. */
    private val MENUS = listOf("gui", "dungeon", "kuudra", "terminals", "buttons", "bloat", "customize", "animations", "crosshair", "sounds", "hud")

    private fun help() {
        modMessage("§fCommands §7(also /skyfart). §8Click one to type it.")
        modMessage(helpLine("/sf §8- open the ClickGUI (on SkyBlock)"))
        modMessage("§f§lMenus")
        for (name in MENUS) USAGE[name]?.firstOrNull()?.let { modMessage(helpLine(it)) }
        modMessage(helpLine("/animations §8- the Animations & Size menu and presets"))
        modMessage("§f§lCommands")
        for ((name, lines) in USAGE) {
            val shown = if (name in MENUS) lines.drop(1) else lines
            shown.forEach { modMessage(helpLine(it)) }
        }
    }

    /** A help line that types its command into chat when clicked (up to the first placeholder). */
    private fun helpLine(line: String): Component {
        val command = line.substringBefore(" §8").split(' ')
            .takeWhile { word -> word.none { it in "<[\"|" } }
            .joinToString(" ")
        val suggestion = if (command == line.substringBefore(" §8")) command else "$command "
        return Component.literal(" §f$line").withStyle { style ->
            style.withClickEvent(ClickEvent.SuggestCommand(suggestion))
                .withHoverEvent(HoverEvent.ShowText(Component.literal("Click to type §f$suggestion")))
        }
    }

    // --- customize

    private fun customize(args: List<Token>) {
        val sub = args.firstOrNull()?.text?.lowercase()
        when {
            args.isEmpty() -> CustomizeScreen.open()
            args.size == 1 && sub == "reset" -> {
                val held = SkyFart.mc.player?.mainHandItem
                if (held == null || held.isEmpty) return modMessage("§7Hold the item to reset.")
                if (CustomItems.reset(held)) modMessage("Reset the look of §f${held.hoverName.string}§7.")
                else modMessage("§7${held.hoverName.string} has no custom look.")
            }
            (args.size == 1 && (sub == "clear" || sub == "clearall")) || (args.size == 2 && sub == "clear" && args[1].text.equals("all", true)) -> {
                val count = CustomItems.clearAll()
                modMessage("Cleared §f$count§7 customized item${if (count == 1) "" else "s"}.")
            }
            else -> usage("customize", "Unknown option \"${args[0].text}\".")
        }
    }

    // --- dev

    private fun dev(args: List<Token>) {
        val value = args.getOrNull(1)?.text?.lowercase()
        when (args.firstOrNull()?.text?.lowercase()) {
            null -> DevScreen.open()
            "location" -> {
                val location = DevTools.Location.entries.firstOrNull { it.id == value }
                if (location == null || args.size != 2) return usage("dev", "Give one place, such as f7, t5, garden or none.")
                DevTools.picked = location
                when {
                    location == DevTools.Location.REAL -> modMessage("SkyFart uses your real location again.")
                    DevTools.location == location -> modMessage("SkyFart now acts as if you were in §f${location.zone}§7.")
                    else -> modMessage("§f${location.zone}§7 is set, but it only counts in singleplayer worlds.")
                }
            }
            "menu" -> {
                val mock = MockMenus.Mock.entries.firstOrNull { it.id == value }
                if (mock == null || args.size != 2) return usage("dev", "Give one test menu.")
                MockMenus.open(mock)
            }
            "sim" -> {
                val run = Simulator.Run.entries.firstOrNull { it.id == value }
                when {
                    args.size != 2 -> usage("dev", "Give one run, next or stop.")
                    value == "next" -> Simulator.next()
                    value == "stop" -> Simulator.stop()
                    run != null -> Simulator.start(run)
                    else -> usage("dev", "No run is named \"$value\".")
                }
            }
            "alert" -> {
                val alert = TestAlerts.Alert.entries.firstOrNull { it.id == value }
                if (alert == null || args.size != 2) return usage("dev", "Give one alert.")
                TestAlerts.simulate(alert)
            }
            "item" -> {
                val item = TestItems.TestItem.entries.firstOrNull { it.id == value }
                if (item == null || args.size != 2) return usage("dev", "Give one test item.")
                TestItems.give(item)
            }
            "log" -> {
                if (args.size != 1) return usage("dev", "/sf dev log takes no arguments.")
                PacketMonitor.log = !PacketMonitor.log
                DevTools.save()
                modMessage(if (PacketMonitor.log) "§fPrinting every packet SkyFart sends." else "Packet log off.")
            }
            "mask" -> {
                if (args.size != 1) return usage("dev", "/sf dev mask takes no arguments.")
                PacketMonitor.mask = !PacketMonitor.mask
                DevTools.save()
                modMessage(if (PacketMonitor.mask) "§fDry run on: what SkyFart would send is stopped and printed here." else "Dry run off: SkyFart's actions are sent again.")
            }
            else -> usage("dev", "Unknown option \"${args[0].text}\".")
        }
    }

    // --- cmdwhitelist

    private fun cmdWhitelist(args: List<Token>) {
        val sub = args.firstOrNull()?.text?.lowercase()
        val name = args.getOrNull(1)?.text
        val list = ChatCommands.whitelist
        when {
            args.isEmpty() || (sub == "list" && args.size == 1) -> {
                if (list.names.isEmpty()) modMessage("§7The chat trigger whitelist is empty. Add a player with /sf cmdwhitelist add <player>.")
                else modMessage("Chat trigger whitelist: §f${list.names.joinToString("§7, §f")}")
                modMessage(if (ChatCommands.whitelistOnly) "§7Only these players can use your triggers." else "§7Triggers are open to everyone; these players can also use the party control ones.")
            }
            (sub == "add" || sub == "remove") && args.size == 2 && name != null -> when {
                !PlayerNames.isValid(name) -> usage("cmdwhitelist", "\"$name\" is not a Minecraft username.")
                sub == "add" -> {
                    modMessage(if (list.add(name)) "§f$name§7 can now use your chat triggers." else "§7$name is already on the whitelist.")
                    ChatCommands.config?.save()
                }
                else -> {
                    modMessage(if (list.remove(name)) "Removed §f$name§7 from the chat trigger whitelist." else "§7$name is not on the whitelist.")
                    ChatCommands.config?.save()
                }
            }
            else -> usage("cmdwhitelist", "Give one player name.")
        }
    }

    // --- nick

    private fun nick(args: List<Token>, rest: (Int) -> String) {
        val sub = args.firstOrNull()?.text
        when {
            args.isEmpty() || (sub.equals("list", true) && args.size == 1) -> listNicks()
            sub.equals("remove", true) -> {
                if (args.size != 2) return usage("nick", "Give one username (or self) to remove.")
                val name = args[1].text
                if (name.equals("self", true)) {
                    if (Nicknames.self == null) return modMessage("§7You have no nickname.")
                    Nicknames.setSelf(null)
                    modMessage("Removed your nickname.")
                } else if (Nicknames.remove(name)) modMessage("Removed the nickname of §f$name§7.")
                else modMessage("§7No nickname for $name.")
            }
            sub.equals("self", true) -> {
                if (args.size < 2) return usage("nick", "Give your nickname.")
                val nickname = rest(1)
                if (nickname.length > Nicknames.MAX_LENGTH) return usage("nick", "Nicknames can be up to ${Nicknames.MAX_LENGTH} characters.")
                Nicknames.setSelf(nickname)
                modMessage("Your name now shows as §r${Nicknames.self}§7 (only for you).")
            }
            args.size >= 2 -> {
                val name = args[0].text
                if (!Nicknames.isValidName(name)) return usage("nick", "\"$name\" is not a Minecraft username.")
                val nickname = rest(1)
                if (nickname.length > Nicknames.MAX_LENGTH) return usage("nick", "Nicknames can be up to ${Nicknames.MAX_LENGTH} characters.")
                Nicknames.set(name, nickname)
                modMessage("§f$name§7 now shows as §r${Nicknames.players.entries.first { it.key.equals(name, true) }.value}§7.")
            }
            else -> usage("nick", "Give a username and a nickname.")
        }
    }

    private fun listNicks() {
        if (Nicknames.self == null && Nicknames.players.isEmpty()) {
            modMessage("§7No nicknames. Set one with /sf nick self <nickname> or /sf nick <username> <nickname>.")
            return
        }
        modMessage("Nicknames §8(${if (Nicknaming.enabled) "only you see them" else "not shown: Nickname is disabled"}):")
        // The real usernames are split by invisible color codes, so the nicknames do not replace them here.
        Nicknames.self?.let { modMessage(Component.literal(" §7You §8→ §r$it ").append(removeButton("self"))) }
        for ((name, nickname) in Nicknames.players) {
            modMessage(Component.literal(" §f${name.toCharArray().joinToString("§f")} §8→ §r$nickname ").append(removeButton(name)))
        }
    }

    private fun removeButton(name: String): Component = Component.literal("§c[x]").withStyle { style ->
        style.withClickEvent(ClickEvent.SuggestCommand("/sf nick remove $name"))
            .withHoverEvent(HoverEvent.ShowText(Component.literal("Click to type /sf nick remove $name")))
    }

    private fun run(input: String) {
        val head = input.trim().substringBefore(' ').lowercase()
        val tokens = try {
            tokenize(input)
        } catch (error: SyntaxError) {
            return usage(head, error.message)
        }
        if (tokens.isEmpty()) return SkyFart.openClickGui()
        val command = tokens[0].text.lowercase()
        val args = tokens.drop(1)
        fun rest(from: Int): String = input.substring(args[from].start).trim()

        when (command) {
            "help", "?" -> help()
            "hud" -> if (args.isEmpty()) SkyFart.openScreen(HudManager) else usage(command, "/sf hud takes no arguments.")
            "pv" -> if (args.size <= 1) SkyBlockPv.open(args.firstOrNull()?.text) else usage(command, "Give one player name.")
            in StatCommands.NAMES -> if (args.isEmpty()) StatCommands.run(command) else usage(command, "/sf $command takes no arguments.")
            in PersonalBestCommands.NAMES -> if (args.size <= (if (command == "pb") 0 else 1)) PersonalBestCommands.run(command, args.firstOrNull()?.text)
            else usage(command, "Too many arguments.")
            "resethud" -> if (args.isEmpty()) {
                HudManager.resetHUDS()
                modMessage("Reset all HUD positions.")
            } else usage(command, "/sf resethud takes no arguments.")
            "resetgui" -> if (args.isEmpty()) {
                ClickGUIModule.resetPositions()
                modMessage("Reset ClickGUI panel positions.")
            } else usage(command, "/sf resetgui takes no arguments.")
            "alias" -> alias(args, ::rest)
            "protectitem" -> when {
                args.isEmpty() -> ProtectItem.toggleHeld()
                args.size == 1 && args[0].text.equals("list", true) -> {
                    modMessage("§f${ProtectItem.uuids.size}§7 protected items and §f${ProtectItem.ids.size}§7 protected item types.")
                    if (!ProtectItem.enabled) modMessage("§7Protect Item is disabled, so nothing is blocked.")
                }
                else -> usage(command, "Unknown option \"${args[0].text}\".")
            }
            "bloat" -> if (args.isEmpty()) ChatBloat.open() else usage(command, "/sf bloat takes no arguments.")
            "animations" -> if (args.isEmpty()) AnimationsScreen.open() else usage(command, "/sf animations takes no arguments; use /animations for presets.")
            "sounds" -> if (args.isEmpty()) SoundMixerScreen.open() else usage(command, "/sf sounds takes no arguments.")
            "gui", "ui" -> if (args.isEmpty()) ClickGUIScreen.open() else usage("gui", "/sf gui takes no arguments.")
            "terminals", "simulator" -> if (args.isEmpty()) TerminalSimulator.open() else usage("terminals", "/sf terminals takes no arguments.")
            "crosshair" -> if (args.isEmpty()) CrosshairScreen.open() else usage(command, "/sf crosshair takes no arguments.")
            "buttons" -> if (args.isEmpty()) InventoryButtonsScreen.open() else usage(command, "/sf buttons takes no arguments.")
            "changelog" -> if (args.isEmpty()) ChangelogScreen.open() else usage("changelog", "/sf changelog takes no arguments.")
            "dungeon", "dungeons" -> if (args.isEmpty()) DungeonScreen.open() else usage("dungeon", "/sf dungeon takes no arguments.")
            "kuudra", "kuudras" -> if (args.isEmpty()) KuudraScreen.open() else usage("kuudra", "/sf kuudra takes no arguments.")
            "dev" -> dev(args)
            "customize" -> customize(args)
            "nick" -> nick(args, ::rest)
            "cmdwhitelist" -> cmdWhitelist(args)
            "filter" -> filter(args)
            in extras -> extras.getValue(command).run(args, ::rest)
            else -> {
                modMessage("§cUnknown command \"/sf ${tokens[0].text}\".")
                help()
            }
        }
    }

    // --- alias

    private fun alias(args: List<Token>, rest: (Int) -> String) {
        val sub = args.firstOrNull()?.text?.lowercase()
        when {
            args.isEmpty() || (sub == "list" && args.size == 1) -> listAliases()
            sub == "remove" -> {
                if (args.size != 2) return usage("alias", "Give exactly one alias name to remove.")
                val name = CommandAliases.normalize(args[1].text)
                if (CommandAliases.remove(name)) modMessage("Removed alias §f/$name")
                else modMessage("§7No alias named /$name.")
            }
            sub == "add" -> if (args.size < 3) usage("alias", "Give a name and a command.") else addAlias(args[1].text, rest(2))
            args.size >= 2 -> addAlias(args[0].text, rest(1))
            else -> usage("alias", "Give a name and a command.")
        }
    }

    private fun addAlias(rawName: String, rawCommand: String) {
        val name = CommandAliases.normalize(rawName)
        val command = rawCommand.trim().trimStart('/').trim()
        if (name.isEmpty() || command.isEmpty()) return usage("alias", "Give a name and a command.")
        if (name.any { it.isWhitespace() }) return usage("alias", "Alias names cannot contain spaces.")
        CommandAliases.add(name, command)
        modMessage("Added alias §f/$name§7 → §f/$command")
    }

    private fun listAliases() {
        if (CommandAliases.aliases.isEmpty()) {
            modMessage("§7No aliases. Add one with /sf alias <name> <command>.")
            return
        }
        modMessage("Aliases:")
        for ((aliasName, command) in CommandAliases.aliases) modMessage(" §f/$aliasName §8→ §7/$command")
    }

    // --- filter

    private fun filter(args: List<Token>) {
        val first = args.firstOrNull() ?: return usage("filter", "Give the text to filter in quotes.")
        val sub = if (first.quoted) null else first.text.lowercase()
        fun quotedText(index: Int): String? {
            if (args.size != index + 1) return null
            val token = args[index]
            return token.text.takeIf { token.quoted && it.isNotBlank() }
        }
        when (sub) {
            null -> {
                val text = quotedText(0) ?: return usage("filter", "Put the text in quotes, and only one text.")
                ChatBloat.announce(ChatBloat.addOrToggle(text))
            }
            "add" -> {
                val text = quotedText(1) ?: return usage("filter", "Put the text in quotes: /sf filter add \"text\"")
                ChatBloat.announce(ChatBloat.addOrToggle(text))
            }
            "remove" -> {
                val text = quotedText(1) ?: return usage("filter", "Put the text in quotes: /sf filter remove \"text\"")
                when {
                    ChatBloat.remove(text) -> modMessage("§7Removed filter §f\"$text\"§7.")
                    ChatBloat.presetFor(text) != null -> modMessage("§7Presets cannot be removed; turn them off in §f/sf bloat§7 or with §f/sf filter \"$text\"§7.")
                    else -> modMessage("§7No custom filter \"$text\". See §f/sf filter list§7.")
                }
            }
            "list" -> if (args.size == 1) listFilters() else usage("filter", "/sf filter list takes no arguments.")
            "clear" -> if (args.size == 1) {
                modMessage("§7Removed §f${ChatBloat.clearCustom()}§7 custom filters.")
            } else usage("filter", "/sf filter clear takes no arguments.")
            else -> usage("filter", "Put the text in quotes: /sf filter \"${args.joinToString(" ") { it.text }}\"")
        }
    }

    private fun listFilters() {
        if (ChatBloat.customFilters.isEmpty()) {
            modMessage("§7No custom filters. Add one with /sf filter \"text\".")
            return
        }
        val state = if (ChatBloat.enabled) "" else " §8(Chat Bloat is disabled)"
        modMessage("Custom filters:$state")
        for (filter in ChatBloat.customFilters) modMessage(" ${if (filter.enabled) "§f●" else "§8○"} §7\"${filter.text}\"")
    }
}
