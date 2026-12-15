package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack

/**
 * Part of [CleanView]: draws every item without the model Hypixel's resource pack gives it, so it looks like the
 * vanilla item it is. `CustomItems` applies it, after the looks set in `/sf customize`. Written for SkyFart.
 */
object SkyBlockTextures {
    const val NAME = "No SkyBlock Textures"

    private val disable = BooleanSetting(NAME, false, desc = "Disables Hypixel's SkyBlock item textures: every item looks like its vanilla Minecraft item. Items you customized with Override SkyBlock Texture off keep theirs.")

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(disable)

    @JvmStatic
    val disabled: Boolean get() = CleanView.enabled && disable.value

    /** Flips the setting. It only works while Clean View is on, so turning it on also turns that on (then true). */
    fun toggle(): Boolean {
        val on = !disabled
        disable.value = on
        val turnedOn = on && !CleanView.enabled
        if (turnedOn) CleanView.toggle()
        CleanView.config?.save()
        return turnedOn
    }

    /** Whether the item or, while worn, the armor is drawn from a resource pack's own files. */
    fun hasOwnTexture(stack: ItemStack): Boolean {
        val model = stack.get(DataComponents.ITEM_MODEL)
        if (model != null && model.namespace != "minecraft") return true
        val armor = stack.get(DataComponents.EQUIPPABLE)?.assetId()?.orElse(null) ?: return false
        return armor.identifier().namespace != "minecraft"
    }
}
