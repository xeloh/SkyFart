package com.skyfart.features.impl.render

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.AlwaysActive
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color

/**
 * Settings for the ClickGUI itself. Bound to Right Shift by default.
 *
 * Ported from Odin's ClickGUIModule (BSD-3-Clause, Copyright (c) 2025, odtheking); the update checker,
 * telemetry and dungeon sync parts are removed, and the default accent is white instead of blue.
 */
@AlwaysActive
object ClickGUIModule : Module(
    name = "Click GUI",
    category = Category.MISC,
    description = "Allows you to customize the UI.",
    key = InputConstants.KEY_RSHIFT,
) {
    val clickGuiScale by NumberSetting("Click GUI Size", 2f, 1.0..4.0, 0.25, desc = "GUI scale the Click GUI is drawn at, whatever the video setting says.")
    val enableNotification by BooleanSetting("Chat notifications", true, desc = "Sends a message when you toggle a module with a keybind.")
    val clickGUIColor by ColorSetting("Color", DEFAULT_ACCENT, desc = "The accent color of the Click GUI.")
    private val openHudEditor by ActionSetting("Open HUD Editor", desc = "Opens the HUD editor when clicked.") { mc.setScreenAndShow(HudManager) }
    private val resetHud by ActionSetting("Reset HUD Positions", desc = "Moves every HUD element back to the top left corner.") { HudManager.resetHUDS() }

    val favoriteColors by MapSetting("Favorite Colors", mutableMapOf<Int, Color>())

    override fun onKeybind() {
        SkyFart.openClickGui()
    }

    override fun onEnable() {
        SkyFart.openClickGui()
        super.onEnable()
        toggle()
    }

    val panelSetting by MapSetting("Panel Data", mutableMapOf<String, PanelData>())

    data class PanelData(var x: Int, var y: Int, var extended: Boolean = true)

    /** The panels changed since these positions were saved (a category is gone): starts over with the default layout. */
    fun dropOldLayout() {
        if (panelSetting.keys.any { it !in Category.categories }) panelSetting.clear()
    }

    fun resetPositions() {
        Category.categories.forEach { (categoryName, category) ->
            panelSetting.getOrPut(categoryName) { PanelData(0, 0) }.apply {
                x = category.x
                y = category.y
                extended = true
            }
        }
        config?.save()
    }
}

/** Crisp white accent (Odin's default is blue). */
private val DEFAULT_ACCENT = Color(240, 240, 240)
