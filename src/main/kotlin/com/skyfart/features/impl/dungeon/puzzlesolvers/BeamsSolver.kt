/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.puzzlesolvers

import com.skyfart.SkyFart.mc
import com.skyfart.events.BlockUpdateEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.RoomEnterEvent
import com.skyfart.features.impl.dungeon.map.tile.DungeonRoom
import com.skyfart.features.impl.dungeon.puzzlesolvers.PuzzleSolvers.onPuzzleComplete
import com.skyfart.utils.*
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawLine
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB

object BeamsSolver {

    private val lanternPairs: List<List<Int>> = JsonResourceLoader.loadJson(Identifier.fromNamespaceAndPath("skyfart", "puzzles/creeper-beams-solutions.json")) ?: emptyList()
    private val currentLanternPairs = HashMap<BlockPos, Pair<BlockPos, Color>>()

    fun onRoomEnter(event: RoomEnterEvent) = with(event.room) {
        if (this?.data?.name != "Creeper Beams") return@with reset()
        recalculateLanternPairs(this)
    }

    private fun recalculateLanternPairs(room: DungeonRoom) {
        currentLanternPairs.clear()

        lanternPairs.forEachIndexed { index, list ->
            val pos = room.getRealCoords(BlockPos(list[0], list[1], list[2])).takeIf { mc.level?.getBlockState(it)?.block == Blocks.SEA_LANTERN } ?: return@forEachIndexed
            val pos2 = room.getRealCoords(BlockPos(list[3], list[4], list[5])).takeIf { mc.level?.getBlockState(it)?.block == Blocks.SEA_LANTERN } ?: return@forEachIndexed

            currentLanternPairs[pos] = pos2 to colors[index % colors.size]
        }
    }

    fun onRenderWorld(event: RenderExtractEvent, beamStyle: BoxStyle, beamsTracer: Boolean, beamsAlpha: Float) {
        if (DungeonUtils.currentRoomName != "Creeper Beams" || currentLanternPairs.isEmpty()) return

        currentLanternPairs.entries.forEach { positions ->
            val color = positions.value.second.withAlpha(beamsAlpha)

            event.drawStyledBox(AABB(positions.key), color, depth = true, style = beamStyle)
            event.drawStyledBox(AABB(positions.value.first), color, depth = true, style = beamStyle)

            if (beamsTracer)
                event.drawLine(listOf(positions.key.center, positions.value.first.center), color = color, depth = false)
        }
    }

    fun onBlockChange(event: BlockUpdateEvent) {
        if (DungeonUtils.currentRoomName != "Creeper Beams") return
        if (event.pos == DungeonUtils.currentRoom?.getRealCoords(BlockPos(15, 69, 15)) && event.old.isAir && event.updated.block == Blocks.CHEST) onPuzzleComplete("Creeper Beams")
        if (
            event.old.block.equalsOneOf(Blocks.PRISMARINE, Blocks.SEA_LANTERN) &&
            event.updated.block.equalsOneOf(Blocks.PRISMARINE, Blocks.SEA_LANTERN)
        ) recalculateLanternPairs(DungeonUtils.currentRoom ?: return)
    }

    fun reset() {
        currentLanternPairs.clear()
    }

    private val colors = listOf(Colors.MINECRAFT_DARK_RED, Colors.MINECRAFT_GREEN, Colors.MINECRAFT_LIGHT_PURPLE, Colors.MINECRAFT_DARK_AQUA, Colors.MINECRAFT_YELLOW, Colors.MINECRAFT_GOLD, Colors.WHITE, Colors.MINECRAFT_DARK_PURPLE, Colors.MINECRAFT_BLUE, Colors.MINECRAFT_AQUA, Colors.MINECRAFT_DARK_GREEN)
}

