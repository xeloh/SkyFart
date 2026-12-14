package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.RomanNumerals
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.minecraft.network.chat.Component

/**
 * Shows Roman numerals from I to XX as numbers: `Sharpness VI` → `Sharpness 6`, `Speed II` → `Speed 2`.
 * Hooks: tooltips through Fabric's tooltip callback, the held item name in `HudMixin`, potion effects in
 * `EffectsInInventoryMixin`.
 */
object ReplaceRomanNumerals : Module(
    name = "Replace Roman Numerals",
    category = Category.INVENTORY,
    description = "Shows Roman numerals from I to XX as numbers in enchantments, item names and potion effects.",
) {
    private val tooltips by BooleanSetting("Tooltips", true, desc = "Replaces numerals in item lore, such as enchantments and potion levels.")
    private val displayNames by BooleanSetting("Display Names", true, desc = "Replaces numerals in item names, in tooltips and above the hotbar.")
    private val potionEffects by BooleanSetting("Potion Effects", true, desc = "Replaces numerals in the potion effects shown next to the inventory.")

    init {
        ItemTooltipCallback.EVENT.register { _, _, _, lines ->
            if (!enabled || lines.isEmpty()) return@register
            for (i in lines.indices) {
                if (if (i == 0) displayNames else tooltips) lines[i] = RomanNumerals.replace(lines[i])
            }
        }
    }

    @JvmStatic
    fun displayName(name: Component): Component = if (enabled && displayNames) RomanNumerals.replace(name) else name

    @JvmStatic
    fun effectName(name: Component): Component = if (enabled && potionEffects) RomanNumerals.replace(name) else name
}
