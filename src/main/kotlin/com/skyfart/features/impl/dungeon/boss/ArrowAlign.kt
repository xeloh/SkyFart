/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.events.EntityInteractEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.Items

object ArrowAlign : Module(
    name = "Arrow Align",
    category = Category.DUNGEONS,
    description = "Shows how many more clicks each arrow of the Arrow Align device needs."
) {
    private val recentClickTimestamps = mutableMapOf<Int, Long>()
    internal val clicksRemaining = mutableMapOf<Int, Int>()
    private var currentFrameRotations: List<Int>? = null
    private var targetSolution: List<Int>? = null
    private val frameGridCorner = BlockPos(-2, 120, 75)
    private val centerBlock = BlockPos(0, 120, 77)

    init {
        on<TickEvent.Server> {
            mc.execute {
                if (DungeonUtils.getF7Phase() != M7Phases.P3) return@execute
                clicksRemaining.clear()
                if ((mc.player?.blockPosition()?.distSqr(centerBlock) ?: return@execute) > 200) {
                    currentFrameRotations = null
                    targetSolution = null
                    return@execute
                }

                currentFrameRotations = getFrames()

                possibleSolutions.forEach { arr ->
                    for (i in arr.indices) {
                        if ((arr[i] == -1 || currentFrameRotations?.get(i) == -1) && arr[i] != currentFrameRotations?.get(i)) return@forEach
                    }

                    targetSolution = arr

                    for (i in arr.indices) {
                        clicksRemaining[i] = calculateClicksNeeded(currentFrameRotations?.get(i) ?: return@forEach, arr[i]).takeIf { it != 0 } ?: continue
                    }
                }
            }
        }

        on<EntityInteractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P3) return@on
            if (entity !is ItemFrame || entity.item.item != Items.ARROW) return@on
            val (x, y, z) = entity.blockPosition()

            val frameIndex = ((y - frameGridCorner.y) + (z - frameGridCorner.z) * 5)
            if (x != frameGridCorner.x || currentFrameRotations?.get(frameIndex) == -1 || frameIndex !in 0..24) return@on

            if (!clicksRemaining.containsKey(frameIndex)) return@on
            recentClickTimestamps[frameIndex] = System.currentTimeMillis()
            currentFrameRotations = currentFrameRotations?.toMutableList()?.apply { this[frameIndex] = (this[frameIndex] + 1) % 8 }

            if (calculateClicksNeeded(currentFrameRotations?.get(frameIndex) ?: return@on, targetSolution?.get(frameIndex) ?: return@on) == 0) clicksRemaining.remove(frameIndex)
        }

        on<RenderExtractEvent> {
            if (clicksRemaining.isEmpty() || DungeonUtils.getF7Phase() != M7Phases.P3) return@on
            clicksRemaining.forEach { (index, clickNeeded) ->
                val colorCode = when {
                    clickNeeded == 0 -> return@forEach
                    clickNeeded < 3 -> 'a'
                    clickNeeded < 5 -> '6'
                    else -> 'c'
                }
                drawText(
                    "§$colorCode$clickNeeded",
                    getFramePositionFromIndex(index).center.addVec(y = 0.1, x = -0.3),
                    1f, false
                )
            }
        }
    }

    private fun getFrames(): List<Int> {
        val itemFrames = mc.level?.entitiesForRendering()?.mapNotNull {
            if (it is ItemFrame && it.item.item == Items.ARROW) it else null
        }?.takeIf { it.isNotEmpty() } ?: return List(25) { -1 }

        return (0..24).map { index ->
            if (recentClickTimestamps[index]?.let { System.currentTimeMillis() - it < 1000 } == true && currentFrameRotations != null)
                currentFrameRotations?.get(index) ?: -1
            else
                itemFrames.find { it.blockPosition() == getFramePositionFromIndex(index) }?.rotation ?: -1
        }
    }

    private fun getFramePositionFromIndex(index: Int): BlockPos =
        frameGridCorner.offset(0, index % 5, index / 5)

    private fun calculateClicksNeeded(currentRotation: Int, targetRotation: Int): Int =
        (8 - currentRotation + targetRotation) % 8

    internal val possibleSolutions = listOf(
        listOf(7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, -1, -1, -1, 7, 1),
        listOf(-1, -1, 7, 7, 5, -1, 7, 1, -1, 5, -1, -1, -1, -1, -1, -1, 7, 5, -1, 1, -1, -1, 7, 7, 1),
        listOf(7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, -1, 7, 5, -1, -1, -1, -1, 5, -1, -1, -1, 3, 3),
        listOf(5, 3, 3, 3, -1, 5, -1, -1, -1, -1, 7, 7, -1, -1, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, -1),
        listOf(5, 3, 3, 3, 3, 5, -1, -1, -1, 1, 7, 7, -1, -1, 1, -1, -1, -1, -1, 1, -1, 7, 7, 7, 1),
        listOf(7, 7, 7, 7, -1, 1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, -1, 7, 7, 7, 1),
        listOf(-1, -1, -1, -1, -1, 1, -1, 1, -1, 1, 1, -1, 1, -1, 1, 1, -1, 1, -1, 1, -1, -1, -1, -1, -1),
        listOf(-1, -1, -1, -1, -1, 1, 3, 3, 3, 3, -1, -1, -1, -1, 1, 7, 7, 7, 7, 1, -1, -1, -1, -1, -1),
        listOf(-1, -1, -1, -1, -1, -1, 1, -1, 1, -1, 7, 1, 7, 1, 3, 1, -1, 1, -1, 1, -1, -1, -1, -1, -1)
    )
}
