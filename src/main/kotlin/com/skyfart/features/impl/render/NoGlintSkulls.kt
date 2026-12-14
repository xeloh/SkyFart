package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState

/**
 * Turns off the enchantment glint on items and armor, and hides skulls and player heads: placed as blocks, worn
 * by players and mobs, or floating on armor stands. Items in menus keep their heads. Hooks: `ItemStackMixin`,
 * `SkullBlockRendererMixin`, `CustomHeadLayerMixin`. Written for SkyFart.
 */
object NoGlintSkulls : Module(
    name = "Disable Glint & Skulls",
    category = Category.RENDER,
    description = "Removes the enchantment glint and hides placed, worn or floating skulls.",
) {
    private val glint by BooleanSetting("Disable Glint", true, desc = "Removes the enchantment shimmer from items and armor.")
    private val placed by BooleanSetting("Hide Placed Skulls", false, desc = "Hides skulls and heads placed as blocks.")
    private val worn by BooleanSetting("Hide Worn Skulls", false, desc = "Hides heads worn by players and mobs (many SkyBlock helmets are heads).")
    private val floating by BooleanSetting("Hide Floating Skulls", false, desc = "Hides heads on armor stands, such as floating heads and decorations.")

    @JvmStatic
    fun foil(foil: Boolean): Boolean = foil && !(enabled && glint)

    @JvmStatic
    fun hidePlaced(): Boolean = enabled && placed

    @JvmStatic
    fun hideHead(state: LivingEntityRenderState): Boolean =
        enabled && if (state is ArmorStandRenderState) floating else worn
}
