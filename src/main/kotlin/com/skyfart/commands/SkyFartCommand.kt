package com.skyfart.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.skyfart.SkyFart
import com.skyfart.clickgui.HudManager
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource

/**
 * `/sf` (alias `/skyfart`):
 * - `/sf` opens the ClickGUI
 * - `/sf hud` opens the HUD editor
 * - `/sf resethud` resets every HUD element's position and scale
 * - `/sf resetgui` resets the ClickGUI panel positions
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
}
