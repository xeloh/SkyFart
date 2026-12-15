package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.SkyBlockItem
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.ItemStack

/**
 * Hypixel rewrites the held tool's data while you mine (drill fuel, Compact, counters). Vanilla then treats it as a
 * different item: the hand dips as if you had switched items, and breaking the current block starts over. This
 * module recognises the tool as the same one.
 *
 * DankersSkyblockMod's Drill Fix (GPL-3.0) gave the idea only; it drops inventory packets, which would hide real
 * changes. This is SkyFart's own code and leaves every packet from the server alone.
 * Hooks: `HeldItemTickMixin` (the dip), `MultiPlayerGameModeMixin` (break progress).
 */
object DrillFix : Module(
    name = "Drill Fix",
    category = Category.RENDER,
    description = "Stops fuel and stat updates on drills and other tools from resetting the hand animation while mining.",
) {
    private val allItems by BooleanSetting("All Items", false, desc = "Also covers items that are not tools, such as swords with kill counters.")
    private val keepProgress by BooleanSetting("Keep Break Progress", false, desc = "Also keeps breaking the same block when the tool's data changes, instead of aborting and starting it over. This changes which break packets are sent.")

    private val TOOL_WORDS = listOf("DRILL", "GAUNTLET", "PICKAXE", "PICKONIMBUS", "CHAINSAW", "TREECAPITATOR", "DICER", "_HOE", "_AXE", "SHOVEL")

    /** Whether [next] is the tool [shown] with only its data changed, so the hand should not dip. */
    @JvmStatic
    fun isSameTool(shown: ItemStack, next: ItemStack): Boolean {
        if (!enabled || shown === next || shown.isEmpty || next.isEmpty || shown.item !== next.item) return false
        val before = SkyBlockItem.of(shown) ?: return false
        val after = SkyBlockItem.of(next) ?: return false
        if (before.id != after.id || before.uuid == null || before.uuid != after.uuid) return false
        return allItems || isTool(next, after.id)
    }

    @JvmStatic
    fun keepsProgress(started: ItemStack, held: ItemStack): Boolean = keepProgress && isSameTool(started, held)

    private fun isTool(stack: ItemStack, id: String): Boolean =
        TOOL_WORDS.any { it in id } || stack.`is`(ItemTags.PICKAXES) || stack.`is`(ItemTags.AXES) || stack.`is`(ItemTags.SHOVELS) || stack.`is`(ItemTags.HOES)
}
