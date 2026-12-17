package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.network.chat.Component

/**
 * Part of [Tweaker]: a Reconnect button next to *Back to Server List* on the disconnect screen, and a question with the same choice when you
 * press *Disconnect* on the pause screen ([DisconnectScreen]). Hooks: `ConnectScreenMixin` (the server last connected
 * to), `DisconnectedScreenMixin` (the button) and `PauseScreenMixin` (the question). The idea is Patcher's, the code is
 * SkyFart's own.
 */
object Reconnect {
    /** Registered on [Tweaker], which saves it. */
    internal val setting = BooleanSetting("Reconnect", true, desc = "Adds a Reconnect button to the disconnect screen, and asks Disconnect or Reconnect when you leave a server.")
    private val enabled get() = Tweaker.enabled && setting.value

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

    /**
     * Asks whether to leave the server or join it again, if [pause]'s Disconnect button was pressed on one that can be
     * joined again. False if there is nothing to ask. [disconnect] is what the button does by itself.
     */
    @JvmStatic
    fun confirm(pause: Screen, disconnect: Runnable): Boolean {
        val server = mc.currentServer ?: last
        if (!enabled || server == null || server.isRealm || mc.isLocalServer) return false
        mc.gui.setScreen(DisconnectScreen(pause, disconnect::run) { rejoin(pause, server) })
        return true
    }

    private fun rejoin(pause: Screen, server: ServerData) {
        // Vanilla's own button asks about an unsent chat report first too.
        mc.reportingContext.draftReportHandled(mc, pause, {
            mc.level?.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE)
            ConnectScreen.startConnecting(JoinMultiplayerScreen(TitleScreen()), mc, ServerAddress.parseString(server.ip), server, false, null)
        }, true)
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
