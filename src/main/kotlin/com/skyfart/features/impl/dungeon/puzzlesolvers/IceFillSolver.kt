/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.puzzlesolvers

import com.skyfart.SkyFart.mc
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.RoomEnterEvent
import com.skyfart.features.impl.dungeon.map.tile.DungeonRoom
import com.skyfart.utils.Color
import com.skyfart.utils.JsonResourceLoader
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.drawLine
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3

object IceFillSolver {

    private val iceFillFloors = JsonResourceLoader.loadJson(Identifier.fromNamespaceAndPath("skyfart", "puzzles/ice-fill-floors.json")) ?: IceFillData(emptyList(), emptyList(), emptyList())
    private val currentPatterns: ArrayList<Vec3> = ArrayList()

    fun onRenderWorld(event: RenderExtractEvent, color: Color) {
        if (currentPatterns.isNotEmpty() && DungeonUtils.currentRoomName == "Ice Fill")
            event.drawLine(currentPatterns, color, true)
    }

    fun onRoomEnter(event: RoomEnterEvent, optimizePatterns: Boolean) = with (event.room) {
        if (this?.data?.name != "Ice Fill" || currentPatterns.isNotEmpty()) return@with
        val patterns = if (optimizePatterns) iceFillFloors.hard else iceFillFloors.easy

        repeat(3) { index ->
            val floorIdentifiers = iceFillFloors.identifier[index]

            for (patternIndex in floorIdentifiers.indices) {
                if (isRealAir(floorIdentifiers[patternIndex][0]) && !isRealAir(floorIdentifiers[patternIndex][1])) {
                    currentPatterns.addAll(patterns[index][patternIndex].map { Vec3(getRealCoords(it)).add(0.5, 0.1, 0.5) })
                    return@repeat
                }
            }
            modMessage("§cFailed to scan floor $index")
        }
    }

    private fun DungeonRoom.isRealAir(pos: BlockPos): Boolean =
        mc.level?.getBlockState(getRealCoords(pos))?.isAir == true

    fun reset() {
        currentPatterns.clear()
    }

    private data class IceFillData(
        val identifier: List<List<List<BlockPos>>>,
        val easy: List<List<List<BlockPos>>>,
        val hard: List<List<List<BlockPos>>>
    )
}
