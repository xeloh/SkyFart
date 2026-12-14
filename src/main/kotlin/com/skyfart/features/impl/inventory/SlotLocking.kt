package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Placeholder for the Inventory batch: exercises integer sliders. */
object SlotLocking : Module(
    name = "Slot Locking",
    category = Category.INVENTORY,
    description = "Placeholder: locks inventory slots so items cannot be moved out of them.",
) {
    val maxLockedSlots by NumberSetting("Max Locked Slots", 9, 1..36, desc = "How many slots can be locked at once.")
    val showLockIcon by BooleanSetting("Show Lock Icon", true, desc = "Draws a lock over locked slots.")
}
