package com.skyfart.features

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.AlwaysActive
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.HudElement
import com.skyfart.config.ModuleConfig
import com.skyfart.events.core.EventBus
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.text
import com.skyfart.utils.render.textDim
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.reflect.full.hasAnnotation

/**
 * Class that represents a module, and handles all of its settings.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking). Event handlers made with `on<...> {}` run while
 * the module is enabled.
 */
abstract class Module(
    val name: String,
    val category: Category,
    @Transient var description: String,
    val key: Int? = InputConstants.UNKNOWN.value,
    toggled: Boolean = false,
) {

    /**
     * Map containing all settings for the module, where the key is the name of the setting.
     *
     * Since the map is a [LinkedHashMap], order is preserved.
     */
    val settings: LinkedHashMap<String, Setting<*>> = linkedMapOf()

    /** What the module's own switch says. This is what is saved. */
    var switchedOn: Boolean = toggled
        private set

    /** Whether the module runs: switched on, and its menu's Master Switch is not off. */
    val enabled: Boolean get() = switchedOn && !category.paused

    @Transient
    var config: ModuleConfig? = null

    /** False for modules edited in a menu of their own (`/sf sounds`, `/sf dungeon`, ...): no block in the ClickGUI. */
    open val inClickGui: Boolean get() = category.panel

    /** Names of older modules merged into this one; their saved settings are carried over once (`ModuleConfig`). */
    open val legacyNames: List<String> get() = emptyList()

    /**
     * For [legacyNames] modules that had a switch of their own: the setting that does that job now. May include this
     * module's own name, when its old switch moved into a setting.
     */
    open val legacySwitches: Map<String, String> get() = emptyMap()

    /** Settings that moved here from a module that still exists, with that module's name; the saved value is carried over once. */
    open val movedSettings: Map<String, String> get() = emptyMap()

    /** Renamed settings, old name to new name, so their saved values are kept. */
    open val legacySettings: Map<String, String> get() = emptyMap()

    protected inline val mc get() = SkyFart.mc

    /** Modules annotated with [AlwaysActive] keep running their logic while disabled. */
    @Transient
    val alwaysActive = this::class.hasAnnotation<AlwaysActive>()

    /** Invoked when the module is enabled. */
    open fun onEnable() {}

    /** Invoked when the module is disabled. */
    open fun onDisable() {}

    /**
     * Invoked when the main keybind is pressed.
     *
     * By default, it toggles the module.
     */
    open fun onKeybind() {
        toggle()
        config?.save()
        if (ClickGUIModule.enableNotification) modMessage("$name ${if (switchedOn) "§fenabled" else "§7disabled"}§r.${if (switchedOn && !enabled) " §7The Master Switch of its menu is off, though." else ""}")
    }

    /** Starts [AlwaysActive] modules, which get events even while disabled. Called when the module is registered. */
    internal fun subscribeIfAlwaysActive() {
        if (alwaysActive) EventBus.subscribe(this)
    }

    /** Flips the module's own switch. Nothing else happens while the Master Switch is off. */
    fun toggle() {
        val before = enabled
        switchedOn = !switchedOn
        if (enabled != before) enabledChanged()
    }

    /** (Un)subscribes the module's event handlers and invokes [onEnable]/[onDisable], after [enabled] changed. */
    internal fun enabledChanged() {
        if (!alwaysActive) {
            if (enabled) EventBus.subscribe(this) else EventBus.unsubscribe(this)
        }
        if (enabled) onEnable()
        else onDisable()
    }

    /** Registers a [Setting] to this module and returns itself. */
    fun <K : Setting<*>> registerSetting(setting: K): K {
        settings[setting.name] = setting
        return setting
    }

    operator fun <K : Setting<*>> K.unaryPlus(): K = registerSetting(this)

    @Suppress("FunctionName")
    fun HUD(
        name: String,
        desc: String,
        toggleable: Boolean = true,
        x: Float = HudElement.DEFAULT_POS,
        y: Float = HudElement.DEFAULT_POS,
        scale: Float = 1f,
        example: GuiGraphicsExtractor.() -> Pair<Int, Int>,
        render: GuiGraphicsExtractor.() -> Unit,
    ): HUDSetting {
        return HUDSetting(name, HudElement(x, y, scale, !toggleable), toggleable, desc, this, example, render)
    }

    @Suppress("FunctionName")
    fun TextHUD(
        name: String,
        desc: String,
        toggleable: Boolean = true,
        x: Float = HudElement.DEFAULT_POS,
        y: Float = HudElement.DEFAULT_POS,
        color: Color = Colors.WHITE,
        example: () -> String,
        line: () -> String?,
    ): HUDSetting = HUD(name, desc, toggleable, x, y, example = { textDim(example(), 0, 0, color) }) {
        line()?.let { text(it, 0, 0, color) }
    }
}
