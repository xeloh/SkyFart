package com.skyfart.features.impl.misc

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.BlockUpdateEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.SkyBlockItem
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.StainedGlassBlock
import net.minecraft.world.level.block.StainedGlassPaneBlock
import net.minecraft.world.level.block.state.BlockState

/**
 * Two things that go wrong while mining on Hypixel.
 *
 * **Drill Fix:** Hypixel rewrites the held tool's data while you mine (drill fuel, Compact, counters). Vanilla then treats it as a
 * different item: the hand dips as if you had switched items, and breaking the current block starts over. This
 * module recognises the tool as the same one.
 *
 * DankersSkyblockMod's Drill Fix (GPL-3.0) gave the idea only; it drops inventory packets, which would hide real
 * changes. This is SkyFart's own code and leaves every packet from the server alone.
 *
 * **Gemstone Desync Fix:** whether a glass pane reaches to the block next to it is worked out by the server, as in
 * Minecraft 1.8, when a block changes. Newer clients only show what they are sent, so panes next to a gemstone you mined
 * keep the shape they had, and you aim at glass that is not there for the server. This gives them the shape vanilla
 * would give them in that moment. Only the block shown on your side changes.
 *
 * Hooks: `HeldItemTickMixin` (the dip), `MultiPlayerGameModeMixin` (break progress).
 */
object MiningFixes : Module(
    name = "Mining Fixes",
    category = Category.MISC,
    description = "Drill Fix: fuel and stat updates on your tool no longer reset the hand animation. Gemstone Desync Fix: glass panes next to a mined gemstone get their right shape.",
) {
    override val legacyNames: List<String> get() = listOf("Drill Fix")

    private val drillFix: Boolean by BooleanSetting("Drill Fix", true, desc = "Stops fuel and stat updates on drills and other tools from resetting the hand animation while mining.")
    private val allItems by BooleanSetting("All Items", false, desc = "Also covers items that are not tools, such as swords with kill counters.").withDependency { drillFix }
    private val keepProgress by BooleanSetting("Keep Break Progress", false, desc = "Also keeps breaking the same block when the tool's data changes, instead of aborting and starting it over. This changes which break packets are sent.").withDependency { drillFix }
    private val gemstoneFix by BooleanSetting("Gemstone Desync Fix", true, desc = "Reshapes the glass panes next to a gemstone that was just mined, as the server sees them. Only on SkyBlock.")

    private val TOOL_WORDS = listOf("DRILL", "GAUNTLET", "PICKAXE", "PICKONIMBUS", "CHAINSAW", "TREECAPITATOR", "DICER", "_HOE", "_AXE", "SHOVEL")

    private class Change(val level: ClientLevel, val pos: BlockPos)

    /** Glass that appeared or went away in this tick. The panes around it are done afterwards, when the change is complete. */
    private val changes = ArrayList<Change>()

    /** Panes reshaped, for the self-test. */
    var reshaped = 0
        private set

    init {
        on<BlockUpdateEvent> {
            if (gemstoneFix && SkyBlockLocation.inSkyBlock && (isGemstone(old) != isGemstone(updated)) && mc.isSameThread) mc.level?.let { changes += Change(it, pos.immutable()) }
        }

        on<TickEvent.End> {
            if (changes.isEmpty()) return@on
            val done = changes.toList()
            changes.clear()
            for (change in done) if (change.level === mc.level) Direction.Plane.HORIZONTAL.forEach { reshape(change.level, change.pos, it) }
        }

        on<LevelEvent.Load> { changes.clear() }
    }

    override fun onDisable() = changes.clear()

    private fun isGemstone(state: BlockState) = state.block is StainedGlassPaneBlock || state.block is StainedGlassBlock

    /** Connects or disconnects the pane [side] of [pos], as vanilla does where it handles block changes itself. */
    private fun reshape(level: ClientLevel, pos: BlockPos, side: Direction) {
        val panePos = pos.relative(side)
        val pane = level.getBlockState(panePos)
        if (pane.block !is StainedGlassPaneBlock) return
        val shape = pane.updateShape(level, level, panePos, side.opposite, pos, level.getBlockState(pos), level.random)
        if (shape == pane || shape.block !== pane.block) return
        level.setBlock(panePos, shape, REDRAW_ONLY)
        reshaped++
    }

    /** `Block.UPDATE_CLIENTS` and `UPDATE_KNOWN_SHAPE`: redraw the block, and leave its neighbours alone. */
    private const val REDRAW_ONLY = 2 or 16

    /** Whether [next] is the tool [shown] with only its data changed, so the hand should not dip. */
    @JvmStatic
    fun isSameTool(shown: ItemStack, next: ItemStack): Boolean {
        if (!enabled || !drillFix || shown === next || shown.isEmpty || next.isEmpty || shown.item !== next.item) return false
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
