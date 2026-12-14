/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.skyfart.features.impl.render.AnimationsScreen
import com.skyfart.features.impl.render.ItemAnimations
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource

/**
 * `/animations`: Item Animations presets and clipboard strings.
 *
 * - `/animations` opens the Animations & Size menu, `/animations help` lists the commands
 * - `/animations presets` lists built-in and saved presets, `/animations preset <name>` applies one
 * - `/animations save <name>` saves the current settings, `/animations delete <name>` removes a saved preset
 * - `/animations export` copies the settings as a string, `/animations import` applies a copied one
 *   (DulkirMod strings work too)
 * - `/animations reset` goes back to vanilla
 */
object AnimationsCommand {

    private val USAGE = listOf(
        "/animations presets §8- list presets",
        "/animations preset <name> §8- apply a preset",
        "/animations save <name> §8- save the current settings",
        "/animations delete <name> §8- delete a preset (built-in ones too)",
        "/animations restore §8- bring deleted built-in presets back",
        "/animations export §8- copy the settings to the clipboard",
        "/animations import §8- apply settings from the clipboard",
        "/animations reset §8- back to vanilla",
    )

    private val SUBCOMMANDS = listOf("help", "presets", "preset", "save", "delete", "export", "import", "reset", "restore")

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        dispatcher.register(
            literal("animations")
                .executes {
                    AnimationsScreen.open()
                    1
                }
                .then(argument("arguments", StringArgumentType.greedyString())
                    .suggests { _, builder ->
                        val input = builder.remaining
                        val words = input.split(' ')
                        val offset = builder.createOffset(builder.start + input.lastIndexOf(' ') + 1)
                        val options = when {
                            words.size == 1 -> SUBCOMMANDS
                            words.size == 2 && words[0].lowercase() in setOf("preset", "delete") ->
                                ItemAnimations.visibleBuiltIns.keys + ItemAnimations.saved.keys
                            else -> emptyList()
                        }
                        options.filter { it.startsWith(words.last(), true) }.forEach(offset::suggest)
                        offset.buildFuture()
                    }
                    .executes { context ->
                        run(StringArgumentType.getString(context, "arguments").trim().split(Regex("\\s+")))
                        1
                    })
        )
    }

    private fun help() {
        modMessage("§fItem Animations §7(Render → Animations & Size, or /sf animations):")
        USAGE.forEach { modMessage(" §f$it") }
    }

    private fun usage(problem: String) {
        modMessage("§c$problem")
        help()
    }

    private fun run(args: List<String>) {
        val sub = args[0].lowercase()
        val name = args.drop(1).joinToString(" ")
        fun noArgs(action: () -> Unit) = if (args.size == 1) action() else usage("/animations $sub takes no arguments.")
        when (sub) {
            "help" -> help()
            "presets", "list" -> noArgs(::listPresets)
            "preset", "load", "apply" -> {
                if (name.isEmpty()) return usage("Give the preset name: /animations preset <name>")
                val values = ItemAnimations.preset(name) ?: return modMessage("§7No preset named \"$name\". See §f/animations presets§7.")
                ItemAnimations.applyValues(values)
                ItemAnimations.turnOn()
                modMessage("§fApplied the §7$name§f preset.")
            }
            "save" -> {
                if (name.isEmpty()) return usage("Give the preset a name: /animations save <name>")
                if (name.lowercase() in ItemAnimations.visibleBuiltIns) return modMessage("§7\"$name\" is a built-in preset; pick another name.")
                ItemAnimations.save(name)
                modMessage("§fSaved the current settings as §7$name§f.")
            }
            "delete", "remove" -> {
                if (name.isEmpty()) return usage("Give the preset name: /animations delete <name>")
                if (ItemAnimations.delete(name)) modMessage("§7Deleted preset §f$name§7.")
                else modMessage("§7No preset named \"$name\".")
            }
            "export" -> noArgs(ItemAnimations::export)
            "import" -> noArgs(ItemAnimations::import)
            "reset" -> noArgs {
                ItemAnimations.applyValues(ItemAnimations.Values())
                modMessage("§fReset the animation settings to vanilla.")
            }
            "restore" -> noArgs {
                ItemAnimations.restoreDefaults()
                modMessage("§fRestored the built-in presets.")
            }
            else -> usage("Unknown option \"${args[0]}\".")
        }
    }

    private fun listPresets() {
        modMessage("§fBuilt-in presets: §7${ItemAnimations.visibleBuiltIns.keys.joinToString(", ").ifEmpty { "none (/animations restore)" }}")
        if (ItemAnimations.saved.isNotEmpty()) modMessage("§fSaved presets: §7${ItemAnimations.saved.keys.joinToString(", ")}")
        modMessage("§7Apply one with §f/animations preset <name>§7.")
    }
}
