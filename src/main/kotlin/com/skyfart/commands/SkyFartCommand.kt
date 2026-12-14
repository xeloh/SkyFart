package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.skyfart.SkyFart
import com.skyfart.clickgui.HudManager
import com.skyfart.features.impl.chat.ChatMacros
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource

/**
 * `/sf` (alias `/skyfart`):
 * - `/sf` opens the ClickGUI
 * - `/sf hud` opens the HUD editor
 * - `/sf resethud` resets every HUD element's position and scale
 * - `/sf resetgui` resets the ClickGUI panel positions
 * - `/sf alias list|add <name> <command>|remove <name>` edits command aliases
 * - `/sf macro list|set <slot> <text>|clear <slot>` edits chat macros
 * - `/sf protectitem` toggles protection of the held item; `/sf protectitem list` shows how many items are protected
 */
object SkyFartCommand {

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
            .then(literal("hud").executes {
                SkyFart.openScreen(HudManager)
                1
            })
            .then(literal("resethud").executes {
                HudManager.resetHUDS()
                modMessage("Reset all HUD positions.")
                1
            })
            .then(literal("resetgui").executes {
                ClickGUIModule.resetPositions()
                modMessage("Reset ClickGUI panel positions.")
                1
            })
            .then(alias())
            .then(macro())
            .then(protectItem())

    private fun alias() = literal("alias")
        .executes { listAliases(); 1 }
        .then(literal("list").executes { listAliases(); 1 })
        .then(literal("add").then(argument("name", StringArgumentType.word())
            .then(argument("command", StringArgumentType.greedyString()).executes { context ->
                val aliasName = CommandAliases.normalize(StringArgumentType.getString(context, "name"))
                val command = StringArgumentType.getString(context, "command").trim().removePrefix("/")
                if (aliasName.isEmpty() || command.isEmpty()) {
                    modMessage("§7Usage: /sf alias add <name> <command>")
                    return@executes 0
                }
                CommandAliases.add(aliasName, command)
                modMessage("Added alias §f/$aliasName§7 → §f/$command")
                1
            })))
        .then(literal("remove").then(argument("name", StringArgumentType.word()).executes { context ->
            val aliasName = CommandAliases.normalize(StringArgumentType.getString(context, "name"))
            if (CommandAliases.remove(aliasName)) modMessage("Removed alias §f/$aliasName")
            else modMessage("§7No alias named /$aliasName.")
            1
        }))

    private fun listAliases() {
        if (CommandAliases.aliases.isEmpty()) {
            modMessage("§7No aliases. Add one with /sf alias add <name> <command>.")
            return
        }
        val state = if (CommandAliases.enabled) "" else " §8(Command Aliases is disabled)"
        modMessage("Aliases:$state")
        for ((aliasName, command) in CommandAliases.aliases) modMessage(" §f/$aliasName §8→ §7/$command")
    }

    private fun protectItem() = literal("protectitem")
        .executes {
            ProtectItem.toggleHeld()
            1
        }
        .then(literal("list").executes {
            modMessage("§f${ProtectItem.uuids.size}§7 protected items and §f${ProtectItem.ids.size}§7 protected item types.")
            if (!ProtectItem.enabled) modMessage("§7Protect Item is disabled, so nothing is blocked.")
            1
        })

    private fun macro() = literal("macro")
        .executes { listMacros(); 1 }
        .then(literal("list").executes { listMacros(); 1 })
        .then(literal("set").then(argument("slot", IntegerArgumentType.integer(1, ChatMacros.MAX_SLOTS))
            .then(argument("text", StringArgumentType.greedyString()).executes { context ->
                val slot = IntegerArgumentType.getInteger(context, "slot")
                ChatMacros.setSlot(slot, StringArgumentType.getString(context, "text").trim())
                modMessage("Macro $slot set. Bind its key in the ClickGUI (Chat → Chat Macros).")
                1
            })))
        .then(literal("clear").then(argument("slot", IntegerArgumentType.integer(1, ChatMacros.MAX_SLOTS)).executes { context ->
            val slot = IntegerArgumentType.getInteger(context, "slot")
            ChatMacros.setSlot(slot, "")
            modMessage("Macro $slot cleared.")
            1
        }))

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
}
