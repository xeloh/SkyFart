package com.skyfart.features.impl.render

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.AlwaysActive
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.utils.Color

/**
 * Settings for the ClickGUI itself, edited in [ClickGUIScreen] (`/sf gui`). Bound to Right Shift by default.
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
    override val inClickGui: Boolean get() = false // its own menu

    val clickGuiScale by NumberSetting("Click GUI Size", 2f, 1.0..4.0, 0.25, desc = "GUI scale the Click GUI is drawn at, whatever the video setting says.")
    val enableNotification by BooleanSetting("Chat notifications", true, desc = "Sends a message when you toggle a module with a keybind.")
    val clickGUIColor by ColorSetting("Color", DEFAULT_ACCENT, desc = "The accent color of the Click GUI.")
    private val openHudEditor by ActionSetting("Open HUD Editor", desc = "Opens the HUD editor when clicked.") { mc.setScreenAndShow(HudManager) }
    private val resetHud by ActionSetting("Reset HUD Positions", desc = "Moves every HUD element back to the top left corner.") { HudManager.resetHUDS() }

    val favoriteColors by MapSetting("Favorite Colors", mutableMapOf<Int, Color>())

    /** The categories whose Master Switch (`/sf dungeon`, `/sf kuudra`) is off. */
    private val pausedMenus by ListSetting("Paused Menus", linkedSetOf<String>())

    /** Before the Master Switch: modules the All Modules switch had turned off. Read once, then empty. */
    private val pausedModules by ListSetting("Paused Modules", linkedSetOf<String>())

    /** After all modules are loaded: turns the saved Master Switches off. */
    internal fun loadPausedMenus() {
        val saved = pausedMenus.toSet()
        for (category in listOf(Category.DUNGEONS, Category.KUUDRA)) {
            val modules = ModuleManager.modulesByCategory[category].orEmpty()
            val turnedOff = modules.filter { it.name in pausedModules }
            if (turnedOff.isNotEmpty() && modules.none { it.switchedOn }) {
                ModuleManager.pause(category, true)
                turnedOff.forEach { it.toggle() }
            } else ModuleManager.pause(category, category.name in saved)
        }
        pausedModules.clear()
    }

    internal fun savePausedMenus() {
        pausedMenus.clear()
        pausedMenus += Category.categories.values.filter { it.paused }.map { it.name }
        config?.save()
    }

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

    /** The panels changed since these positions were saved (a panel is gone): starts over with the default layout. */
    fun dropOldLayout() {
        val panels = Category.panels.map { it.name }
        if (panelSetting.keys.any { it !in panels }) panelSetting.clear()
    }

    fun resetPositions() {
        Category.panels.forEach { category ->
            panelSetting.getOrPut(category.name) { PanelData(0, 0) }.apply {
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
