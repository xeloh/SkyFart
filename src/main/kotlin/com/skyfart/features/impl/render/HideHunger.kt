package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.utils.skyblock.SkyBlockLocation

/** Part of [CleanView]: hides the hunger bar above the hotbar (`HudMixin`); SkyBlock has no hunger. */
object HideHunger {
    private val hide = BooleanSetting("Hide Hunger", false, desc = "Hides the hunger bar above the hotbar.")
    private val skyBlockOnly = BooleanSetting("Hunger: SkyBlock Only", true, desc = "Only hides the hunger bar while you are on SkyBlock.").withDependency { hide.value }

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(hide, skyBlockOnly)

    /** Times the hunger bar was skipped, for the self-test. */
    var hiddenFrames = 0
        private set

    @JvmStatic
    fun shouldHide(): Boolean {
        val hidden = CleanView.enabled && hide.value && (!skyBlockOnly.value || SkyBlockLocation.inSkyBlock)
        if (hidden) hiddenFrames++
        return hidden
    }
}
