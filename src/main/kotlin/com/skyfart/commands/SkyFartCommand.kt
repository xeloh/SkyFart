package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import com.skyfart.SkyFart
import com.skyfart.clickgui.HudManager
import com.skyfart.features.impl.chat.ChatBloat
import com.skyfart.features.impl.chat.ChatMacros
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.features.impl.render.AnimationsScreen
import com.skyfart.features.impl.misc.SoundMixerScreen
import com.skyfart.features.impl.misc.Nicknames
import com.skyfart.features.impl.customize.CustomItems
import com.skyfart.features.impl.customize.CustomizeScreen
import com.skyfart.features.impl.hud.CrosshairScreen
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import java.util.concurrent.CompletableFuture

/**
 * `/sf` (alias `/skyfart`). Everything after `/sf` is parsed here rather than by Brigadier, so that any wrong
 * input (unknown subcommand, missing or extra arguments, missing quotes) prints the exact valid format instead of
 * a generic error. Arguments may be wrapped in double quotes; `\"` inside quotes is a literal quote.
 *
 * - `/sf` opens the ClickGUI, `/sf help` lists every command
 * - `/sf hud`, `/sf resethud`, `/sf resetgui`
 * - `/sf alias [list]`, `/sf alias [add] <name> <command>`, `/sf alias remove <name>` (a leading `/` on the name is fine)
 * - `/sf macro [list]`, `/sf macro set <slot> <text>`, `/sf macro clear <slot>`
 * - `/sf protectitem [list]`
 * - `/sf bloat` opens the Chat Bloat menu
 * - `/sf animations` opens the Animations & Size menu
 * - `/sf sounds` opens the Sound Mixer, `/sf crosshair` the Custom Crosshair menu
 * - `/sf customize [reset|clear]` opens the item customizer, or resets the held item / every item
 * - `/sf nick [list]`, `/sf nick self <nickname>`, `/sf nick <username> <nickname>`, `/sf nick remove <username|self>`
 * - `/sf filter [add] "text"`, `/sf filter remove "text"`, `/sf filter list`, `/sf filter clear`
 */
object SkyFartCommand {

    private val USAGE = linkedMapOf(
        "help" to listOf("/sf help §8- this list"),
        "hud" to listOf("/sf hud §8- open the HUD editor"),
        "resethud" to listOf("/sf resethud §8- reset HUD positions"),
        "resetgui" to listOf("/sf resetgui §8- reset ClickGUI panel positions"),
        "alias" to listOf(
            "/sf alias [list]",
            "/sf alias [add] <name> <command> §8- e.g. /sf alias /b /hub",
            "/sf alias remove <name>",
        ),
        "macro" to listOf(
            "/sf macro [list]",
            "/sf macro set <1-${ChatMacros.MAX_SLOTS}> <text>",
            "/sf macro clear <1-${ChatMacros.MAX_SLOTS}>",
        ),
        "protectitem" to listOf("/sf protectitem §8- protect/unprotect the held item", "/sf protectitem list"),
        "bloat" to listOf("/sf bloat §8- open the Chat Bloat menu"),
        "animations" to listOf("/sf animations §8- open the Animations & Size menu (also /animations)"),
        "sounds" to listOf("/sf sounds §8- open the Sound Mixer"),
        "crosshair" to listOf("/sf crosshair §8- open the Custom Crosshair menu"),
        "customize" to listOf(
            "/sf customize §8- change the look of the held item (type, head, dye)",
            "/sf customize reset §8- reset the held item's look",
            "/sf customize clear §8- reset every customized item",
        ),
        "nick" to listOf(
            "/sf nick list §8- show your nicknames",
            "/sf nick self <nickname> §8- your own nickname (& color codes work)",
            "/sf nick <username> <nickname> §8- a nickname for another player",
            "/sf nick remove <username|self>",
        ),
        "filter" to listOf(
            "/sf filter [add] \"text\" §8- hide messages containing the text (toggles if it exists)",
            "/sf filter remove \"text\"",
            "/sf filter list",
            "/sf filter clear",
        ),
    )

    private val SUBCOMMANDS = mapOf(
        "alias" to listOf("list", "add", "remove"),
        "macro" to listOf("list", "set", "clear"),
        "protectitem" to listOf("list"),
        "filter" to listOf("add", "remove", "list", "clear"),
        "customize" to listOf("reset", "clear"),
        "nick" to listOf("list", "self", "remove"),
    )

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
            .then(argument("arguments", StringArgumentType.greedyString())
                .suggests { _, builder -> suggest(builder) }
                .executes { context ->
                    run(StringArgumentType.getString(context, "arguments"))
                    1
                })

    // --- parsing

    private class Token(val text: String, val quoted: Boolean, val start: Int)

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

    private fun usage(command: String, problem: String? = null) {
        if (problem != null) modMessage("§c$problem")
        val lines = USAGE[command] ?: return help()
        modMessage(if (lines.size == 1) "§7Usage: §f${lines[0]}" else "§7Usage:")
        if (lines.size > 1) lines.forEach { modMessage(" §f$it") }
    }

    /** Commands that open a menu, listed first in the help. */
    private val MENUS = listOf("bloat", "customize", "animations", "crosshair", "sounds", "hud")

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
            args.size == 1 && (sub == "clear" || sub == "clearall") -> {
                val count = CustomItems.clearAll()
                modMessage("Cleared §f$count§7 customized item${if (count == 1) "" else "s"}.")
            }
            else -> usage("customize", "Unknown option \"${args[0].text}\".")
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
                if (nickname.length > 48) return usage("nick", "Nicknames can be up to 48 characters.")
                Nicknames.setSelf(nickname)
                modMessage("Your name now shows as §r${Nicknames.self}§7 (only for you).")
            }
            args.size >= 2 -> {
                val name = args[0].text
                if (!Nicknames.isValidName(name)) return usage("nick", "\"$name\" is not a Minecraft username.")
                val nickname = rest(1)
                if (nickname.length > 48) return usage("nick", "Nicknames can be up to 48 characters.")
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
        modMessage("Nicknames §8(only you see them):")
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
            "resethud" -> if (args.isEmpty()) {
                HudManager.resetHUDS()
                modMessage("Reset all HUD positions.")
            } else usage(command, "/sf resethud takes no arguments.")
            "resetgui" -> if (args.isEmpty()) {
                ClickGUIModule.resetPositions()
                modMessage("Reset ClickGUI panel positions.")
            } else usage(command, "/sf resetgui takes no arguments.")
            "alias" -> alias(args, ::rest)
            "macro" -> macro(args, ::rest)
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
            "crosshair" -> if (args.isEmpty()) CrosshairScreen.open() else usage(command, "/sf crosshair takes no arguments.")
            "customize" -> customize(args)
            "nick" -> nick(args, ::rest)
            "filter" -> filter(args)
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
        val state = if (CommandAliases.enabled) "" else " §8(Command Aliases is disabled)"
        modMessage("Aliases:$state")
        for ((aliasName, command) in CommandAliases.aliases) modMessage(" §f/$aliasName §8→ §7/$command")
    }

    // --- macro

    private fun macro(args: List<Token>, rest: (Int) -> String) {
        val sub = args.firstOrNull()?.text?.lowercase()
        fun slot(index: Int): Int? = args.getOrNull(index)?.text?.toIntOrNull()?.takeIf { it in 1..ChatMacros.MAX_SLOTS }
        when {
            args.isEmpty() || (sub == "list" && args.size == 1) -> listMacros()
            sub == "set" -> {
                val slot = slot(1) ?: return usage("macro", "The slot must be a number from 1 to ${ChatMacros.MAX_SLOTS}.")
                if (args.size < 3) return usage("macro", "Give the text the macro sends.")
                ChatMacros.setSlot(slot, rest(2))
                modMessage("Macro $slot set. Bind its key in the ClickGUI (Chat → Chat Macros).")
            }
            sub == "clear" -> {
                val slot = slot(1) ?: return usage("macro", "The slot must be a number from 1 to ${ChatMacros.MAX_SLOTS}.")
                if (args.size != 2) return usage("macro", "/sf macro clear takes only a slot.")
                ChatMacros.setSlot(slot, "")
                modMessage("Macro $slot cleared.")
            }
            else -> usage("macro", "Unknown option \"${args[0].text}\".")
        }
    }

    private fun listMacros() {
        val used = ChatMacros.slots.withIndex().filter { it.value.text.value.isNotBlank() }
        if (used.isEmpty()) {
            modMessage("§7No macros. Set one with /sf macro set <slot> <text>.")
            return
        }
        val state = if (ChatMacros.enabled) "" else " §8(Chat Macros is disabled)"
        modMessage("Macros:$state")
        for ((index, slot) in used) {
            modMessage(" §f${index + 1}§8 [§7${slot.key.boundKey.displayName.string}§8] §7${slot.text.value}")
        }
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

    // --- suggestions

    private fun suggest(builder: SuggestionsBuilder): CompletableFuture<Suggestions> {
        val input = builder.remaining
        val words = input.split(' ')
        val offset = builder.createOffset(builder.start + input.lastIndexOf(' ') + 1)
        val current = words.last()
        val options = when (words.size) {
            1 -> USAGE.keys.toList()
            2 -> SUBCOMMANDS[words[0].lowercase()].orEmpty()
            else -> emptyList()
        }
        options.filter { it.startsWith(current, true) }.forEach(offset::suggest)
        return offset.buildFuture()
    }
}
