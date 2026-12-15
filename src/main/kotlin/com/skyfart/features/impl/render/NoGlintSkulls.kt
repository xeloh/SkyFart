package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState

/**
 * Part of [CleanView]: turns off the enchantment glint on items and armor, and hides skulls and player heads: placed
 * as blocks, worn by players and mobs, or floating on armor stands. Items in menus keep their heads. Hooks:
 * `ItemStackMixin`, `SkullBlockRendererMixin`, `CustomHeadLayerMixin`. Written for SkyFart.
 */
object NoGlintSkulls {
    private val glint = BooleanSetting("Disable Glint", true, desc = "Removes the enchantment shimmer from items and armor.")
    private val placed = BooleanSetting("Hide Placed Skulls", false, desc = "Hides skulls and heads placed as blocks.")
    private val worn = BooleanSetting("Hide Worn Skulls", false, desc = "Hides heads worn by players and mobs (many SkyBlock helmets are heads).")
    private val floating = BooleanSetting("Hide Floating Skulls", false, desc = "Hides heads on armor stands, such as floating heads and decorations.")

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(glint, placed, worn, floating)

    @JvmStatic
    fun foil(foil: Boolean): Boolean = foil && !(CleanView.enabled && glint.value)

    @JvmStatic
    fun hidePlaced(): Boolean = CleanView.enabled && placed.value

    @JvmStatic
    fun hideHead(state: LivingEntityRenderState): Boolean =
        CleanView.enabled && if (state is ArmorStandRenderState) floating.value else worn.value
}
