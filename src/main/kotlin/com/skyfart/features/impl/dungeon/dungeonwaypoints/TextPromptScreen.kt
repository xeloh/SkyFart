/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.dungeonwaypoints

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.components.PromptDialog
import com.skyfart.ui.compose.UiHost
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

class TextPromptScreen(val promptTitle: String) : SkyFartScreen(Component.literal(promptTitle)) {
    private var callback: (String) -> Unit = {}

    override val ui = UiHost {
        PromptDialog(promptTitle, { callback(it) }, { mc.gui.setScreen(null) }, scrim = false)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
        ui.render(graphics, width, height, mouseX, mouseY)
    }

    override fun removed() {
        super.removed()
        ui.dispose()
    }

    fun setCallback(callback: (String) -> Unit): TextPromptScreen {
        this.callback = callback
        return this
    }
}
