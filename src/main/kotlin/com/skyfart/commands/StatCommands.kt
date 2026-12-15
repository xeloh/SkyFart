package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.skyfart.SkyFart.mc
import com.skyfart.utils.ServerStats
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource

/**
 * `/ping`, `/tps` and `/fps`, also as `/sf ping`, `/sf tps` and `/sf fps`: a line in your own chat. Always there,
 * whichever modules are on.
 */
object StatCommands {
    val NAMES = listOf("ping", "tps", "fps")

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        for (name in NAMES) dispatcher.register(literal(name).executes {
            run(name)
            1
        })
    }

    fun run(name: String) {
        when (name) {
            "ping" -> ServerStats.measurePing { modMessage(if (it == null) "§7Ping is not known yet." else "§7Ping: §f$it ms") }
            "tps" -> modMessage("§7TPS: §f${ServerStats.tpsText}")
            "fps" -> modMessage("§7FPS: §f${mc.fps}")
        }
    }
}
