/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.events.*
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB

object SimonSays : Module(
    name = "Simon Says",
    category = Category.DUNGEONS,
    description = "Boxes the buttons of the Simon Says device in the order to press them."
) {
    private val firstColor by ColorSetting("First Color", Colors.MINECRAFT_GREEN.withAlpha(0.5f), true, desc = "The color of the first button.")
    private val secondColor by ColorSetting("Second Color", Colors.MINECRAFT_GOLD.withAlpha(0.5f), true, desc = "The color of the second button.")
    private val thirdColor by ColorSetting("Third Color", Colors.MINECRAFT_RED.withAlpha(0.5f), true, desc = "The color of the buttons after the second.")
    private val style by SelectorSetting("Style", BoxStyle.FILLED_OUTLINE, desc = "The style of the box rendering.")

    private val startButton = BlockPos(110, 121, 91)
    internal val clickInOrder = ArrayList<BlockPos>()
    private var lastLanternTick = 0L
    private var clickNeeded = 0
    private var firstPhase = true

    private fun resetSolution() {
        clickInOrder.clear()
        clickNeeded = 0
        lastLanternTick = ServerTick.now
    }

    init {
        on<LevelEvent.Load> {
            resetSolution()
            firstPhase = true
        }

        on<BlockUpdateEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P3) return@on

            if (pos == startButton && updated.block == Blocks.STONE_BUTTON && updated.getValue(BlockStateProperties.POWERED)) {
                resetSolution()
                firstPhase = true
                return@on
            }

            if (pos.y !in 120..123 || pos.z !in 92..95) return@on

            when (pos.x) {
                111 ->
                    if (updated.block == Blocks.OBSIDIAN && old.block == Blocks.SEA_LANTERN && pos !in clickInOrder) {
                        clickInOrder.add(pos.immutable())
                        lastLanternTick = ServerTick.now
                        if (!firstPhase) return@on
                        devMessage(if (clickInOrder.size == 2) "size == 2 reverse." else if (clickInOrder.size == 3) "size == 3 reverse again + skip first" else return@on)
                        when (clickInOrder.size) {
                            2 -> clickInOrder.reverse()
                            3 -> clickInOrder.removeAt(clickInOrder.lastIndex - 1)
                        }
                    }

                110 ->
                    if (updated.block == Blocks.AIR) {
                        if (grid.count { mc.level?.getBlockState(it)?.isAir == true } > 8) resetSolution()
                    } else if (old.block == Blocks.STONE_BUTTON && updated.block == Blocks.STONE_BUTTON && updated.getValue(BlockStateProperties.POWERED)) {
                        clickNeeded = clickInOrder.indexOf(pos.east()) + 1
                        if (clickNeeded >= clickInOrder.size) {
                            resetSolution()
                            firstPhase = false
                        }
                    }
            }
        }

        on<TickEvent.Server> {
            if (DungeonUtils.getF7Phase() != M7Phases.P3 || !firstPhase) return@on

            if (ServerTick.now - lastLanternTick > 11 &&grid.count { mc.level?.getBlockState(it)?.block == Blocks.STONE_BUTTON } > 8) {
                devMessage("Grid reset detected. (${clickInOrder.size})")
                firstPhase = false
            }
        }

        on<RenderExtractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P3 || clickNeeded >= clickInOrder.size) return@on

            for (index in clickNeeded until clickInOrder.size) {
                with(clickInOrder[index]) {
                    val color = when (index) {
                        clickNeeded -> firstColor
                        clickNeeded + 1 -> secondColor
                        else -> thirdColor
                    }

                    drawStyledBox(AABB(x + 0.05, y + 0.37, z + 0.3, x - 0.15, y + 0.63, z + 0.7), color, style, true)
                }
            }
        }
    }

    private val grid = setOf(
        BlockPos(110, 123, 92), BlockPos(110, 123, 93), BlockPos(110, 123, 94), BlockPos(110, 123, 95),
        BlockPos(110, 122, 92), BlockPos(110, 122, 93), BlockPos(110, 122, 94), BlockPos(110, 122, 95),
        BlockPos(110, 121, 92), BlockPos(110, 121, 93), BlockPos(110, 121, 94), BlockPos(110, 121, 95),
        BlockPos(110, 120, 92), BlockPos(110, 120, 93), BlockPos(110, 120, 94), BlockPos(110, 120, 95),
    )
}
