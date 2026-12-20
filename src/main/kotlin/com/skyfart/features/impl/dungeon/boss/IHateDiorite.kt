/*
 * Ported from LayBalt-QOL (The Unlicense), which has the color options from OdinClient (BSD-3-Clause, Copyright (c) 2026,
 * Starred); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/** Only your own copy of the world changes. Glass is as solid as diorite, so you stand, aim and walk the same way. */
object IHateDiorite : Module(
    name = "I Hate Diorite",
    category = Category.DUNGEONS,
    description = "Shows the diorite pillars of Storm's fight (F7 phase 2) as glass. Only you see it.",
) {
    private val glass: Glass by SelectorSetting("Glass", Glass.PILLAR_COLORS, desc = "Pillar Colors gives each pillar the color of its pad: lime, yellow, purple and red.")

    enum class Glass(val dye: DyeColor? = null) {
        PILLAR_COLORS, RANDOM, CLEAR,
        WHITE(DyeColor.WHITE), ORANGE(DyeColor.ORANGE), MAGENTA(DyeColor.MAGENTA), LIGHT_BLUE(DyeColor.LIGHT_BLUE),
        YELLOW(DyeColor.YELLOW), LIME(DyeColor.LIME), PINK(DyeColor.PINK), GRAY(DyeColor.GRAY), LIGHT_GRAY(DyeColor.LIGHT_GRAY),
        CYAN(DyeColor.CYAN), PURPLE(DyeColor.PURPLE), BLUE(DyeColor.BLUE), BROWN(DyeColor.BROWN), GREEN(DyeColor.GREEN),
        RED(DyeColor.RED), BLACK(DyeColor.BLACK),
    }

    private class Pillar(x: Int, z: Int, val color: DyeColor) {
        val blocks: List<BlockPos> = BlockPos.betweenClosed(x - 3, 169, z - 3, x + 3, 206, z + 3).map { it.immutable() }
    }

    private val pillars by lazy {
        listOf(Pillar(46, 41, DyeColor.LIME), Pillar(46, 65, DyeColor.YELLOW), Pillar(100, 65, DyeColor.PURPLE), Pillar(100, 41, DyeColor.RED))
    }

    /** What was replaced, with the diorite that was there and the glass that took its place. */
    private val replaced = HashMap<BlockPos, Pair<BlockState, BlockState>>()
    private var shown: Glass? = null

    /** Ticks between two looks at the pillars, which the server builds up and breaks during the fight. */
    private const val INTERVAL = 4
    private var ticks = 0

    /** Change clients, do not tell neighbours: nothing is updated around the block. */
    private const val FLAGS = 2 or 16

    init {
        on<LevelEvent.Load> { replaced.clear() }

        on<TickEvent.End> {
            if (++ticks % INTERVAL != 0 || DungeonUtils.getF7Phase() != M7Phases.P2) return@on
            if (shown != glass) {
                restore(level)
                shown = glass
            }
            for (pillar in pillars) for (pos in pillar.blocks) {
                val state = level.getBlockState(pos)
                if (state.block != Blocks.DIORITE && state.block != Blocks.POLISHED_DIORITE) continue
                val new = glassFor(pillar)
                level.setBlock(pos, new, FLAGS)
                replaced[pos] = state to new
            }
        }
    }

    private fun glassFor(pillar: Pillar): BlockState {
        val dye = when (glass) {
            Glass.PILLAR_COLORS -> pillar.color
            Glass.RANDOM -> DyeColor.entries.random()
            else -> glass.dye ?: return Blocks.GLASS.defaultBlockState()
        }
        return Blocks.STAINED_GLASS.pick(dye).defaultBlockState()
    }

    /** Puts the diorite back, except where the server has changed the block since. */
    private fun restore(level: ClientLevel) {
        for ((pos, states) in replaced) if (level.getBlockState(pos) == states.second) level.setBlock(pos, states.first, FLAGS)
        replaced.clear()
    }

    override fun onDisable() {
        super.onDisable()
        mc.level?.let(::restore)
        shown = null
    }
}
