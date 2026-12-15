package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Less clutter around mobs, in one module with sections: name tags ([HideMobNametags]) and death animations
 * ([NoDeathAnimation]). Each part keeps its own switches; this module turns them all on or off.
 */
object CleanMobs : Module(
    name = "Clean Mobs",
    category = Category.RENDER,
    description = "Hides mob health tags, dying mobs and 0❤ tags; each in its own section.",
) {
    override val legacyNames: List<String> get() = listOf("Hide Mob Nametags", "No Death Animation")

    init {
        registerSetting(SectionSetting("Name Tags"))
        HideMobNametags.settings.forEach(::registerSetting)
        registerSetting(SectionSetting("Death Animation"))
        NoDeathAnimation.settings.forEach(::registerSetting)
    }
}
