package com.skyfart.features.impl.misc

import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component

/**
 * Asks before leaving a server from the pause screen ([Reconnect]): *Leave Server* on the left, *Reconnect* on the right,
 * Escape to go back to [pause]. This is Minecraft's own confirmation screen, so resource packs style it like any other.
 */
class DisconnectScreen(private val pause: Screen, disconnect: () -> Unit, reconnect: () -> Unit) : ConfirmScreen(
    { leave -> if (leave) disconnect() else reconnect() },
    Component.literal("Disconnect"),
    Component.literal("Would you like to Leave Server or Reconnect?"),
    Component.literal("Leave Server"),
    Component.literal("Reconnect"),
) {
    /** Vanilla counts Escape as the right button, which would reconnect here. */
    override fun keyPressed(event: KeyEvent): Boolean {
        if (!event.isEscape) return super.keyPressed(event)
        onClose()
        return true
    }

    override fun onClose() = minecraft.gui.setScreen(pause)
}
