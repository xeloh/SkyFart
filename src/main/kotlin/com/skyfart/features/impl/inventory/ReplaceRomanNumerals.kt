package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.RomanNumerals
import net.minecraft.network.chat.Component

/**
 * Shows Roman numerals from I to XX as numbers: `Sharpness VI` → `Sharpness 6`, `Speed II` → `Speed 2`.
 * Hooks: the finished tooltip in `ItemStackMixin`, the held item name in `HudMixin`, potion effects in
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

    /**
     * The finished tooltip of an item (`ItemStackMixin`, at the return of `ItemStack.getTooltipLines`): line 0 is the
     * item name, the rest is lore. Returns a new list when something changed, as the original may be immutable.
     */
    @JvmStatic
    fun tooltip(lines: List<Component>): List<Component> {
        if (!enabled || lines.isEmpty() || (!displayNames && !tooltips)) return lines
        var result: MutableList<Component>? = null
        for (i in lines.indices) {
            if (!(if (i == 0) displayNames else tooltips)) continue
            val replaced = RomanNumerals.replace(lines[i])
            if (replaced === lines[i]) continue
            val list = result ?: ArrayList(lines).also { result = it }
            list[i] = replaced
        }
        return result ?: lines
    }

    @JvmStatic
    fun displayName(name: Component): Component = if (enabled && displayNames) RomanNumerals.replace(name) else name

    /** Tiers the Profile Viewer writes out itself (collections and minions). */
    fun tier(numeral: String): String = if (enabled) RomanNumerals.replace(numeral) else numeral

    @JvmStatic
    fun effectName(name: Component): Component = if (enabled && potionEffects) RomanNumerals.replace(name) else name
}
