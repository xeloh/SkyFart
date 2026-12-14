package com.skyfart.features.impl.inventory

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Placeholder for the Inventory batch: exercises keybind settings. */
object ItemProtection : Module(
    name = "Item Protection",
    category = Category.INVENTORY,
    description = "Placeholder: stops you from dropping or selling protected items.",
) {
    val protectKey by KeybindSetting("Protect Key", InputConstants.UNKNOWN, desc = "Press while hovering an item to protect it.")
    val protectStarred by BooleanSetting("Protect Starred Items", true, desc = "Automatically protects dungeon-starred items.")
}
