/*
 * Ported from LayBalt-QOL's I4 Helper (The Unlicense); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/**
 * What the Sharp Shooter device of F7 (the fourth device, "I4") shows while you stand on its plate: the block to shoot,
 * the ones that are done and a guess for the next one. It only looks at the blocks, see [update].
 */
class SharpShooter {
    val done = LinkedHashSet<BlockPos>()

    /** The emerald block, and the point between two blocks to aim at: a Terminator's arrows then cover both. */
    var target: BlockPos? = null
        private set
    var targetAim: Vec3? = null
        private set

    /** The order is random, so this is only the best place to have the next arrows land. */
    var next: BlockPos? = null
        private set
    var nextAim: Vec3? = null
        private set

    /** Looks at the nine blocks. True if another one lit up. */
    fun update(level: Level): Boolean {
        val lit = blocks.find { level.getBlockState(it).block == Blocks.EMERALD_BLOCK }
        val last = target
        if (last != null && last != lit && isOff(level, last)) done += last
        if (lit == last) return false

        target = lit
        targetAim = lit?.let(::aimAt)
        next = null
        nextAim = null
        if (lit == null) return false
        // Shot down, but lit once more: it was not done after all.
        done -= lit
        guess(level, lit)
        return true
    }

    fun reset() {
        done.clear()
        target = null
        targetAim = null
        next = null
        nextAim = null
    }

    private fun isOff(level: Level, pos: BlockPos) = level.getBlockState(pos).block == OFF

    private fun guess(level: Level, lit: BlockPos) {
        val left = blocks.filter { it != lit && it !in done && isOff(level, it) }
        // The arrows for the lit block are already on their way to its neighbour.
        val other = left.map { it to aimAt(it) }.let { all -> all.filter { it.second != targetAim }.ifEmpty { all } }
        // Two open blocks side by side: one shot covers both.
        val pairs = other.filter { (pos) -> left.any { it.y == pos.y && abs(it.x - pos.x) == 2 } }
        val (pos, aim) = pairs.ifEmpty { other }.randomOrNull() ?: return
        next = pos
        nextAim = aim
    }

    private fun aimAt(pos: BlockPos): Vec3 {
        val x = when (pos.x) {
            68 -> 67.5
            64 -> 65.5
            else -> {
                val leftDone = pos.west(2) in done
                val rightDone = pos.east(2) in done
                if (leftDone == rightDone) listOf(65.5, 67.5).random() else if (leftDone) 67.5 else 65.5
            }
        }
        return Vec3(x, pos.y + 1.0, pos.z.toDouble())
    }

    companion object {
        val blocks get() = ArrowsDevice.devicePositions
        private val OFF = Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE)

        /** Whether you stand on the pressure plate in front of the device. */
        fun isOnPlate(player: Player) = abs(player.y - 127.0) < 0.5 && player.x in 62.0..65.0 && player.z in 34.0..37.0
    }
}
