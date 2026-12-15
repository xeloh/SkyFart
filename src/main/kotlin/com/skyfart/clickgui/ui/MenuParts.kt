package com.skyfart.clickgui.ui

import androidx.compose.runtime.*
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.features.Module
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.UiNode
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.roundedRect

/**
 * Building blocks shared by SkyFart's dedicated menus (`/sf crosshair`, `/sf customize`, `/sf nick`, ...), drawn
 * like the ClickGUI: charcoal panel, white text, a white accent bar on what is on.
 */
object MenuParts {
    const val PAD = 8
    const val HEADER = 22
    const val MODULE_ROW = 24
    const val LABEL = 16
    const val FOOTER = 8

    /** The panel's rounded top with a bold title. */
    @Composable
    fun Header(title: String, width: Int, note: () -> String = { "" }): UiNode =
        Box().size(width, HEADER).drawBehind { graphics ->
            graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.top(GuiTheme.RADIUS))
            graphics.textCentered("§l$title", x, y, right, bottom)
            val text = note()
            if (text.isNotEmpty()) graphics.textMiddle(text, right - PAD - mc.font.width(text), y, bottom, GuiTheme.disabledText.rgba)
        }

    /** The panel's rounded bottom. */
    @Composable
    fun Footer(width: Int): UiNode = Box().size(width, FOOTER).drawBehind { graphics ->
        graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.bottom(GuiTheme.RADIUS))
    }

    /** A row with the module's name and its on/off switch (modules with a menu have no ClickGUI block). */
    @Composable
    fun ModuleSwitch(module: Module, width: Int): UiNode {
        val on = watch { module.enabled }
        return Box {
            Switch(on) { module.toggle() }.at(width - PAD - 24, (MODULE_ROW - SWITCH_HEIGHT) / 2)
        }
            .size(width, MODULE_ROW)
            .background(0f) { GuiTheme.background.rgba }
            .drawBehind { graphics ->
                if (on) graphics.fill(x + 2, y + 5, x + 2 + GuiTheme.ACCENT_BAR, bottom - 5, GuiTheme.accent.rgba)
                graphics.textMiddle(module.name, x + PAD + 4, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
                val note = if (on) "§7on" else "§8off: settings are kept"
                graphics.textMiddle(note, right - PAD - 30 - mc.font.width(note), y, bottom, GuiTheme.disabledText.rgba)
            }
    }

    /** A bold section title with a divider line, and a [note] on the right. */
    @Composable
    fun Label(title: String, width: Int = GuiTheme.ROW_WIDTH, note: String = ""): UiNode = Box().size(width, LABEL).drawBehind { graphics ->
        graphics.fill(x, bottom - 1, right, bottom, GuiTheme.surface.rgba)
        graphics.textMiddle("§l$title", x + 2, y, bottom - 1, Colors.WHITE.rgba)
        if (note.isNotEmpty()) graphics.textMiddle(note, right - 2 - mc.font.width(note), y, bottom - 1, GuiTheme.disabledText.rgba)
    }

    /** The module's own setting widgets for [names], in order, following their visibility rules. */
    @Composable
    fun Settings(module: Module, names: List<String>) {
        for (name in names) {
            val setting = module.settings[name] as? RenderableSetting<*> ?: continue
            key(name) {
                val visible = watch { setting.visibilityDependency?.invoke() != false }
                if (visible) setting.Content()
            }
        }
    }
}
