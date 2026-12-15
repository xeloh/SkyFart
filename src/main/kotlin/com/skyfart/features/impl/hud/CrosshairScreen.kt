package com.skyfart.features.impl.hud

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Row
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.height
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

/**
 * The Custom Crosshair menu (`/sf crosshair`): the module switch and every setting on the left, a live
 * preview on the right, as large as in game.
 */
object CrosshairScreen : SkyFartScreen(Component.literal("Custom Crosshair")) {

    private const val SETTINGS = GuiTheme.ROW_WIDTH
    private const val PREVIEW = 150
    private const val WIDTH = SETTINGS + PREVIEW
    private const val BUTTONS = 26

    fun open() = SkyFart.openScreen(this)

    private fun bodyHeight() = (ui.height - 40 - MenuParts.HEADER - MenuParts.MODULE_ROW - BUTTONS - MenuParts.FOOTER).coerceIn(120, 260)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Custom Crosshair", WIDTH)
                MenuParts.ModuleSwitch(CustomCrosshair, WIDTH)
                Row {
                    ScrollColumn(SETTINGS, { bodyHeight() }) {
                        MenuParts.Settings(CustomCrosshair, CustomCrosshair.MENU_SETTINGS)
                    }.background(0f) { GuiTheme.background.rgba }
                    Box().size(PREVIEW, 0).height { bodyHeight() }.drawBehind { graphics ->
                        graphics.fill(x, y, right, bottom, GuiTheme.background.rgba)
                        // A sky-and-ground backdrop so light and dark colors both show.
                        val top = y + 4
                        val mid = (top + bottom - 4) / 2
                        graphics.fill(x + 6, top, right - 8, mid, 0xFF7FA6D9.toInt())
                        graphics.fill(x + 6, mid, right - 8, bottom - 4, 0xFF5B7F3A.toInt())
                        CustomCrosshair.drawPreview(graphics, (x + 6 + right - 8) / 2, mid)
                        graphics.textCentered("§8Actual size (GUI scale ${mc.window.guiScale})", x, bottom - 16, right, bottom - 4)
                    }
                }
                Box {
                    Button("Reset Settings", 100, 18) {
                        CustomCrosshair.MENU_SETTINGS.forEach { CustomCrosshair.settings[it]?.reset() }
                    }.at(WIDTH - MenuParts.PAD - 100, 4)
                }.size(WIDTH, BUTTONS).background(0f) { GuiTheme.background.rgba }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - (MenuParts.HEADER + MenuParts.MODULE_ROW + bodyHeight() + BUTTONS + MenuParts.FOOTER)) / 2 })
                .dropShadow()
        }
    }

    override fun init() {
        super.init()
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    override fun onClose() {
        CustomCrosshair.config?.save()
        super.onClose()
    }
}
