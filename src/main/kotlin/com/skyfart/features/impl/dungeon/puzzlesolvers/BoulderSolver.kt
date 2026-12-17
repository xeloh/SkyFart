/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.puzzlesolvers

import com.skyfart.SkyFart.mc
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.RoomEnterEvent
import com.skyfart.events.UseItemOnPostEvent
import com.skyfart.utils.Color
import com.skyfart.utils.JsonResourceLoader
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.AABB

object BoulderSolver {
    private data class BoxPosition(val render: AABB, val click: BlockPos)
    private var currentPositions = mutableListOf<BoxPosition>()
    private val solutions: Map<String, List<List<Int>>> = JsonResourceLoader.loadJson(Identifier.fromNamespaceAndPath("skyfart", "puzzles/boulder-solutions.json")) ?: emptyMap()

    fun onRoomEnter(event: RoomEnterEvent) = with(event.room) {
        if (this?.data?.name != "Boulder") return@with reset()
        var str = ""
        for (z in 24 downTo 9 step 3) {
            for (x in 24 downTo 6 step 3) {
                str += if (mc.level?.getBlockState(getRealCoords(BlockPos(x, 66, z)))?.isAir == true) "0" else "1"
            }
        }
        currentPositions = solutions[str]?.map { sol ->
            val render = getRealCoords(BlockPos(sol[0], 65, sol[1]))
            val click = getRealCoords(BlockPos(sol[2], 65, sol[3]))
            BoxPosition(AABB(render), click)
        }?.toMutableList() ?: return@with
    }

    fun onRenderWorld(event: RenderExtractEvent, showAllBoulderClicks: Boolean, boulderStyle: BoxStyle, boulderColor: Color) {
        if (DungeonUtils.currentRoomName != "Boulder" || currentPositions.isEmpty()) return
        if (showAllBoulderClicks) currentPositions.forEach {
            event.drawStyledBox(it.render, boulderColor, boulderStyle, false)
        } else currentPositions.firstOrNull()?.let {
            event.drawStyledBox(it.render, boulderColor, boulderStyle, false)
        }
    }

    fun playerInteract(event: UseItemOnPostEvent) {
        currentPositions.remove(currentPositions.firstOrNull { it.click == event.hitResult.blockPos })
    }

    fun reset() {
        currentPositions = mutableListOf()
    }
}
