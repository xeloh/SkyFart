package com.skyfart.features.impl.misc

import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.network.chat.Component

/**
 * A Reconnect button next to *Back to Server List* on the disconnect screen. Hooks: `ConnectScreenMixin` (the server
 * last connected to) and `DisconnectedScreenMixin` (the button). The idea is Patcher's, the code is SkyFart's own.
 */
object Reconnect : Module(
    name = "Reconnect",
    category = Category.MISC,
    description = "Adds a Reconnect button to the disconnect screen, which joins the last server again.",
    toggled = true,
) {
    private const val BUTTON_WIDTH = 150
    private const val GAP = 4

    private var last: ServerData? = null

    init {
        // A singleplayer world or a Realm cannot be joined again by address, and the server before it is not meant.
        ClientPlayConnectionEvents.JOIN.register { _, _, client ->
            if (client.currentServer?.isRealm != false) last = null
        }
    }

    @JvmStatic
    fun connecting(server: ServerData) {
        last = server
    }

    /** The bottom row of the disconnect screen: [back], with a Reconnect button next to it if there is a server to join. */
    @JvmStatic
    fun row(back: LayoutElement, parent: Screen): LayoutElement {
        val server = last
        if (!enabled || server == null || back !is Button || !mc.allowsMultiplayer()) return back
        back.width = BUTTON_WIDTH
        val reconnect = Button.builder(Component.literal("Reconnect")) {
            ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(server.ip), server, false, null)
        }.width(BUTTON_WIDTH).tooltip(Tooltip.create(Component.literal("Join ${server.name} again"))).build()
        return LinearLayout.horizontal().spacing(GAP).apply {
            addChild(back)
            addChild(reconnect)
        }
    }
}
