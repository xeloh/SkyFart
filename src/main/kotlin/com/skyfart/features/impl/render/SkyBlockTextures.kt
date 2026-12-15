package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * Shown in [CleanView], but works whether that module is on or off: draws items without the model Hypixel's resource
 * pack gives them, so they look like the vanilla item they are. Items that are plain paper underneath (Abiphones,
 * Vacuums, most newer items) have no vanilla look of their own and keep their texture. `CustomItems` applies it,
 * after the looks set in `/sf customize`. Written for SkyFart.
 */
object SkyBlockTextures {
    const val NAME = "No SkyBlock Textures"

    private val disable = BooleanSetting(NAME, false, desc = "Disables Hypixel's SkyBlock item textures: items look like their vanilla Minecraft item. Items that are only paper underneath (Abiphones, Vacuums, ...) and items you customized with Override SkyBlock Texture off keep theirs. Works even while Clean View is off.")

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(disable)

    @JvmStatic
    val disabled: Boolean get() = disable.value

    fun toggle() {
        disable.value = !disable.value
        CleanView.config?.save()
    }

    /** Whether this setting changes [stack]: it (or the armor, while worn) is drawn from a resource pack's own files. */
    fun strips(stack: ItemStack): Boolean {
        if (stack.`is`(Items.PAPER)) return false
        val model = stack.get(DataComponents.ITEM_MODEL)
        if (model != null && model.namespace != "minecraft") return true
        val armor = stack.get(DataComponents.EQUIPPABLE)?.assetId()?.orElse(null) ?: return false
        return armor.identifier().namespace != "minecraft"
    }
}
