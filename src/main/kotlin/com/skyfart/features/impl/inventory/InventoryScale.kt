package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

/**
 * Draws container screens at their own scale, independent of the HUD and menus.
 *
 * Hooks: `ScreenMixin` shrinks the container's layout size, `GuiMixin` scales its drawing and
 * `MouseHandlerMixin` maps the cursor into the scaled space. Feature idea from DulkirMod-Fabric (MPL-2.0).
 */
object InventoryScale : Module(
    name = "Inventory Scale",
    category = Category.INVENTORY,
    description = "Scales inventories and containers without changing the HUD or menu scale. Reopen a container to apply.",
) {
    private val scale by NumberSetting("Scale", 1.0f, 0.5..2.0, 0.05, desc = "Multiplier on top of your GUI scale.", unit = "x")

    /** The scale for [screen]: the setting for container screens while enabled, otherwise 1. */
    @JvmStatic
    fun scaleFor(screen: Screen?): Float = if (enabled && screen is AbstractContainerScreen<*>) scale else 1f

    /**
     * The scale applied to what is being drawn right now: set by `GuiMixin` only while it draws a scaled container,
     * so HUD and other drawing in the same frame are never affected.
     */
    @JvmStatic
    var renderScale: Float = 1f

    /** The scale of the screen that is open right now. */
    @JvmStatic
    fun current(): Float = scaleFor(mc.gui.screen())
}
