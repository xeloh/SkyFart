package com.skyfart.features.impl.misc

import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Row
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Asks before leaving a server from the pause screen ([Reconnect]): *Disconnect* on the left, *Reconnect* on the right,
 * Escape to go back to [pause].
 */
class DisconnectScreen(
    private val pause: Screen,
    private val server: String,
    private val disconnect: () -> Unit,
    private val reconnect: () -> Unit,
) : SkyFartScreen(Component.literal("Disconnect")) {

    private companion object {
        const val WIDTH = 240
        const val TEXT = 34
        const val BUTTON = 20
        const val GAP = 8
        const val BUTTON_WIDTH = (WIDTH - MenuParts.PAD * 2 - GAP) / 2
        const val HEIGHT = MenuParts.HEADER + TEXT + BUTTON + MenuParts.FOOTER
    }

    /** A second click while the game is already leaving must not count. */
    private var chosen = false

    private fun choose(action: () -> Unit) {
        if (chosen) return
        chosen = true
        ui.dismiss()
        action()
    }

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Disconnect", WIDTH)
                Box().size(WIDTH, TEXT).background(0f) { GuiTheme.background.rgba }.drawBehind { graphics ->
                    graphics.textCentered("Leave ${ellipsized(server, WIDTH - 60)}?", x, y, right, y + 14)
                    graphics.textCentered("§7Reconnect leaves and joins again.", x, y + 13, right, y + 27)
                }
                Box {
                    Row(GAP) {
                        Button("Disconnect", BUTTON_WIDTH, BUTTON) { choose(disconnect) }
                        Button("Reconnect", BUTTON_WIDTH, BUTTON) { choose(reconnect) }
                    }.at(MenuParts.PAD, 0)
                }.size(WIDTH, BUTTON).background(0f) { GuiTheme.background.rgba }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - HEIGHT) / 2 })
                .dropShadow()
        }
    }

    override fun init() {
        super.init()
        chosen = false
        ui.scale = ClickGUIModule.clickGuiScale / minecraft.window.guiScale
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    override fun onClose() {
        ui.dismiss()
        minecraft.gui.setScreen(pause)
    }
}
