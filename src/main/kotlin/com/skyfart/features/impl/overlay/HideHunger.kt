package com.skyfart.features.impl.overlay

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.SkyBlockLocation

/** Hides the hunger bar above the hotbar (`HudMixin`); SkyBlock has no hunger. */
object HideHunger : Module(
    name = "Hide Hunger",
    category = Category.OVERLAY,
    description = "Hides the hunger bar on the HUD.",
) {
    private val skyBlockOnly by BooleanSetting("SkyBlock Only", true, desc = "Only hides the hunger bar while you are on SkyBlock.")

    /** Times the hunger bar was skipped, for the self-test. */
    var hiddenFrames = 0
        private set

    @JvmStatic
    fun shouldHide(): Boolean {
        val hide = enabled && (!skyBlockOnly || SkyBlockLocation.inSkyBlock)
        if (hide) hiddenFrames++
        return hide
    }
}
