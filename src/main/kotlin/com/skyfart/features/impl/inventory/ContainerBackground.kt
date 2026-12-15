package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import net.minecraft.util.ARGB

/** Part of [StorageOverlay]: replaces the dark gradient behind inventories and containers (hook: `ScreenMixin`). */
object ContainerBackground {
    private val on = BooleanSetting("Custom Background", true, desc = "Sets how dark the overlay behind every inventory and container is.")
    private val opacity = NumberSetting("Opacity", 50, 0..100, 1, desc = "Opacity of the dark overlay. 0% is fully transparent.", unit = "%")
        .withDependency { on.value }

    /** Registered on [StorageOverlay], which saves them. */
    val settings: List<Setting<*>> = listOf(on, opacity)

    val enabled: Boolean get() = StorageOverlay.enabled && on.value

    @JvmStatic
    fun overlayColor(): Int = ARGB.color(opacity.value * 255 / 100, 16, 16, 16)
}
