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
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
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
 * - `/sf sounds` opens the Sound Mixer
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
    )

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        dispatcher.register(build("sf"))
        dispatcher.register(build("skyfart"))
    }

    private fun build(name: String): LiteralArgumentBuilder<FabricClientCommandSource> =
        literal(name)
            .executes {
                SkyFart.openScreen(SkyFart.clickGUI)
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

    private fun help() {
        modMessage("§fCommands §7(also /skyfart):")
        modMessage(" §f/sf §8- open the ClickGUI")
        USAGE.values.flatten().forEach { modMessage(" §f$it") }
    }

    private fun run(input: String) {
        val head = input.trim().substringBefore(' ').lowercase()
        val tokens = try {
            tokenize(input)
        } catch (error: SyntaxError) {
            return usage(head, error.message)
        }
        if (tokens.isEmpty()) return SkyFart.openScreen(SkyFart.clickGUI)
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
