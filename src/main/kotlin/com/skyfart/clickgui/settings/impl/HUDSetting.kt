package com.skyfart.clickgui.settings.impl

import com.skyfart.SkyFart
import androidx.compose.runtime.Composable
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.Icon
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.features.Module
import com.skyfart.ui.compose.watch
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier

class HUDSetting(
    name: String,
    hud: HudElement,
    private val toggleable: Boolean = false,
    desc: String,
    val module: Module,
    private val example: GuiGraphicsExtractor.() -> Pair<Int, Int>,
    private val render: GuiGraphicsExtractor.() -> Unit,
) : RenderableSetting<HudElement>(name, desc), Saving {

    override val default: HudElement = hud
    override var value: HudElement = default

    val isEnabled: Boolean get() = module.enabled && value.enabled
    val hud get() = value

    fun draw(graphics: GuiGraphicsExtractor) = graphics.drawAtHud(hud) { render() }

    fun drawExample(graphics: GuiGraphicsExtractor) {
        val (width, height) = graphics.drawAtHud(hud) { example() }
        hud.measure(width, height)
    }

    @Composable
    override fun Content() {
        SettingRow {
            if (toggleable) Switch(watch { hud.enabled }, onClick = { hud.enabled = !hud.enabled })
            Icon(MOVEMENT, SWITCH_HEIGHT, onClick = { mc.setScreenAndShow(HudManager) })
        }
    }

    override fun write(gson: Gson): JsonElement = value.write()

    override fun read(element: JsonElement, gson: Gson) = value.read(element, toggleable)

    private companion object {
        val MOVEMENT: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "textures/movementicon.png")
    }
}