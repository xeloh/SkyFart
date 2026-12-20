package com.skyfart.dev

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/**
 * The blocks the [Simulator] places, and what was there before, so that all of it can be taken away again.
 * Only used on the thread of the singleplayer server. Large areas are placed a few milliseconds per tick.
 */
internal object Arena {

    /** Places the next block. False when there is nothing left. */
    fun interface Job {
        fun next(): Boolean
    }

    /** Blocks between two lights. */
    private const val LIGHTS = 10
    private const val TIME_PER_TICK = 15_000_000L
    private const val FLAGS = Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE or Block.UPDATE_SUPPRESS_DROPS or Block.UPDATE_SKIP_ON_PLACE

    private val before = Long2ObjectLinkedOpenHashMap<BlockState>()
    private val jobs = ArrayDeque<Job>()
    private var level: ServerLevel? = null

    val busy: Boolean get() = jobs.isNotEmpty()

    /** How many blocks differ from the player's own world. */
    val changed: Int get() = before.size

    fun tick() {
        val end = System.nanoTime() + TIME_PER_TICK
        while (System.nanoTime() < end) {
            val job = jobs.firstOrNull() ?: return
            for (i in 0 until 64) if (!job.next()) {
                jobs.removeFirst()
                break
            }
        }
    }

    fun add(level: ServerLevel, job: Job) {
        this.level = level
        jobs += job
    }

    /** Containers and other blocks with contents that were there before are left alone: their contents could not be put back. */
    fun set(level: ServerLevel, pos: BlockPos, state: BlockState) {
        this.level = level
        if (level.isOutsideBuildHeight(pos)) return
        val old = level.getBlockState(pos)
        if (old == state) return
        val key = pos.asLong()
        val own = before.get(key)
        if (own == null) {
            if (old.hasBlockEntity()) return
            before.put(key, old)
        } else if (own == state) before.remove(key)
        level.setBlock(pos, state, FLAGS)
    }

    /** A flat floor with [height] blocks of air above it, lit invisibly so that no monsters of the world spawn on it. */
    fun floor(level: ServerLevel, x: IntRange, y: Int, z: IntRange, height: Int) {
        val pos = BlockPos.MutableBlockPos(x.first, y, z.first)
        val stone = Blocks.SMOOTH_STONE.defaultBlockState()
        val air = Blocks.AIR.defaultBlockState()
        val light = Blocks.LIGHT.defaultBlockState()
        add(level) {
            val lit = pos.y == y + 1 && Math.floorMod(pos.x, LIGHTS) == 0 && Math.floorMod(pos.z, LIGHTS) == 0
            set(level, pos, if (pos.y == y) stone else if (lit) light else air)
            when {
                pos.x < x.last -> pos.x += 1
                pos.z < z.last -> pos.set(x.first, pos.y, pos.z + 1)
                pos.y < y + height -> pos.set(x.first, pos.y + 1, z.first)
                else -> return@add false
            }
            true
        }
    }

    /** Something to stand on below [pos], if there is nothing, and room for the player. */
    fun ground(level: ServerLevel, pos: BlockPos) {
        if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty) {
            for (block in BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, -1, 1))) set(level, block, Blocks.SMOOTH_STONE.defaultBlockState())
        }
        for (block in listOf(pos, pos.above())) {
            if (!level.getBlockState(block).getCollisionShape(level, block).isEmpty) set(level, block, Blocks.AIR.defaultBlockState())
        }
    }

    /** Puts everything back. [now]: at once, because the server is stopping. */
    fun restore(now: Boolean) {
        jobs.clear()
        val level = level ?: return
        val job = Job {
            if (before.isEmpty()) return@Job false
            val key = before.lastLongKey()
            level.setBlock(BlockPos.of(key), before.removeLast(), FLAGS)
            true
        }
        if (!now) {
            jobs += job
            return
        }
        do {} while (job.next())
        this.level = null
    }
}
