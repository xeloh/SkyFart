package com.skyfart.features.impl.misc

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Small changes to the game window and vanilla's interface. Hooks: `ClientPacketListenerMixin` (the loading screen),
 * `AbstractRecipeBookScreenMixin` and `HudMixin`. [BorderlessFullscreen], [MuteOnAltTab] and [Reconnect] have their own files.
 */
object Tweaks : Module(
    name = "Tweaks",
    category = Category.MISC,
    description = "Small changes to Minecraft itself: no loading screen, borderless fullscreen, mute on Alt Tab, Reconnect buttons, no recipe book button.",
    toggled = true,
) {
    override val legacyNames: List<String> get() = listOf("Tweaker", "Reconnect", MuteOnAltTab.NAME, BorderlessFullscreen.NAME)
    override val legacySwitches: Map<String, String> get() = listOf("Reconnect", MuteOnAltTab.NAME, BorderlessFullscreen.NAME).associateWith { it }
    override val movedSettings: Map<String, String> get() = mapOf("Remove Loading Screen" to "Camera Utils")

    private val noLoading by BooleanSetting("Remove Loading Screen", false, desc = "Shows the world right away instead of \"Loading terrain...\" when you change islands. You still cannot move until it is loaded.")

    init {
        +BorderlessFullscreen.setting
        +MuteOnAltTab.setting
        +MuteOnAltTab.volume
        +Reconnect.setting
    }

    private val hideRecipeBook by BooleanSetting("Hide Recipe Book", false, desc = "Hides the green recipe book button in inventories and crafting tables.")
    private val hideHeldItemName by BooleanSetting("Hide Held Item Name", false, desc = "Hides the item name that pops up above the hotbar when you switch items.")

    /** Only the screen: the client tells the server that it is ready at the same time as with it. */
    @JvmStatic
    fun hideLoading(): Boolean = enabled && noLoading

    @JvmStatic
    fun shouldHideRecipeBook(): Boolean = enabled && hideRecipeBook

    @JvmStatic
    fun shouldHideHeldItemName(): Boolean = enabled && hideHeldItemName
}
