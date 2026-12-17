package com.skyfart.features.impl.render

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.features.impl.inventory.ProfileViewer
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.offset
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

/** The settings of the ClickGUI itself (`/sf gui`), and the switch of the Profile Viewer, which has no block there either. */
object ClickGUIScreen : SkyFartScreen(Component.literal("SkyFart GUI")) {

    private const val WIDTH = GuiTheme.ROW_WIDTH

    fun open() = SkyFart.openScreen(this)

    private fun bodyHeight() = (ui.height - 40 - MenuParts.HEADER - MenuParts.MODULE_ROW - MenuParts.FOOTER).coerceIn(100, 220)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("SkyFart GUI", WIDTH)
                ScrollColumn(WIDTH, { bodyHeight() }) {
                    MenuParts.Settings(ClickGUIModule, ClickGUIModule.settings.keys.toList())
                    MenuParts.ModuleSwitch(ProfileViewer, WIDTH)
                    MenuParts.Settings(ProfileViewer, ProfileViewer.settings.keys.toList())
                }.background(0f) { GuiTheme.background.rgba }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - (MenuParts.HEADER + bodyHeight() + MenuParts.FOOTER)) / 2 })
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
        ClickGUIModule.config?.save()
        super.onClose()
    }
}
