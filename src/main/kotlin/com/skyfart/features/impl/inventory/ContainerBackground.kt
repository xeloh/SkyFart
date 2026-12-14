package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.util.ARGB

/** Replaces the dark gradient behind inventories and containers (hook: `ScreenMixin`). */
object ContainerBackground : Module(
    name = "Container Background",
    category = Category.INVENTORY,
    description = "Adjusts how dark the overlay behind inventories and containers is.",
) {
    private val opacity by NumberSetting("Opacity", 50, 0..100, 1, desc = "Opacity of the dark overlay. 0% is fully transparent.", unit = "%")

    @JvmStatic
    fun overlayColor(): Int = ARGB.color(opacity * 255 / 100, 16, 16, 16)
}
