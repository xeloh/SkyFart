package com.skyfart.commands

import com.mojang.brigadier.Command
import com.mojang.brigadier.CommandDispatcher
import com.skyfart.SkyFart
import com.skyfart.features.impl.inventory.ProtectItem
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.event.Event
import net.minecraft.resources.Identifier

/**
 * `/protectitem`, the same as `/sf protectitem`. LayBalt-QOL has a command of that name for its own Protect Item, so
 * this one is registered after all other mods' and hands the command back while SkyFart's Protect Item is off.
 */
object ProtectItemCommand {
    private const val NAME = "protectitem"
    private val LATE: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "late")

    fun init() {
        ClientCommandRegistrationCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE)
        ClientCommandRegistrationCallback.EVENT.register(LATE) { dispatcher, _ -> register(dispatcher) }
    }

    private fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        val other: Command<FabricClientCommandSource>? = dispatcher.root.getChild(NAME)?.command
        dispatcher.register(literal(NAME).executes { context ->
            if (ProtectItem.enabled || other == null) {
                ProtectItem.toggleHeld()
                1
            } else other.run(context)
        })
    }
}
