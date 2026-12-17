package com.skyfart.features.impl.misc

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/** Small changes to vanilla's interface (hooks: `AbstractRecipeBookScreenMixin`, `HudMixin`), and [Reconnect]. */
object Tweaker : Module(
    name = "Tweaker",
    category = Category.MISC,
    description = "Small changes to Minecraft's own interface: Reconnect buttons, no recipe book button, no held item name.",
    toggled = true,
) {
    override val legacyNames: List<String> get() = listOf("Reconnect")
    override val legacySwitches: Map<String, String> get() = mapOf("Reconnect" to "Reconnect")

    init {
        +Reconnect.setting
    }

    private val hideRecipeBook by BooleanSetting("Hide Recipe Book", false, desc = "Hides the green recipe book button in inventories and crafting tables.")
    private val hideHeldItemName by BooleanSetting("Hide Held Item Name", false, desc = "Hides the item name that pops up above the hotbar when you switch items.")

    @JvmStatic
    fun shouldHideRecipeBook(): Boolean = enabled && hideRecipeBook

    @JvmStatic
    fun shouldHideHeldItemName(): Boolean = enabled && hideHeldItemName
}
