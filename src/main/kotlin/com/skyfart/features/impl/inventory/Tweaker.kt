package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Small vanilla UI tweaks (hooks: `AbstractRecipeBookScreenMixin`, `HudMixin`). */
object Tweaker : Module(
    name = "Tweaker",
    category = Category.INVENTORY,
    description = "Hides small vanilla UI elements.",
) {
    private val hideRecipeBook by BooleanSetting("Hide Recipe Book", true, desc = "Hides the green recipe book button in inventories and crafting tables.")
    private val hideHeldItemName by BooleanSetting("Hide Held Item Name", false, desc = "Hides the item name that pops up above the hotbar when you switch items.")

    @JvmStatic
    fun shouldHideRecipeBook(): Boolean = enabled && hideRecipeBook

    @JvmStatic
    fun shouldHideHeldItemName(): Boolean = enabled && hideHeldItemName
}
