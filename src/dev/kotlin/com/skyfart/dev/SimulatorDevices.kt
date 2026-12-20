package com.skyfart.dev

import com.skyfart.SkyFart.mc
import com.skyfart.dev.Simulator.block
import com.skyfart.dev.Simulator.later
import com.skyfart.dev.Simulator.level
import com.skyfart.dev.Simulator.say
import com.skyfart.dev.Simulator.selfName
import com.skyfart.features.impl.dungeon.boss.ArrowAlign
import com.skyfart.features.impl.dungeon.boss.ArrowsDevice
import com.skyfart.utils.modMessage
import com.skyfart.utils.toFixed
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.projectile.arrow.AbstractArrow
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/**
 * Practice for three devices of Goldor's phase, each as a phase of the [Simulator]'s *Devices* run: Simon Says, Arrow
 * Align and Sharp Shooter. They stand where SkyFart's own solvers look for them, take your real clicks and arrows, and
 * start over when they are done. The singleplayer server plays them, so nothing here reaches another one.
 *
 * Written for SkyFart from how the solvers read the devices. Goldor's fourth device, the lamps with levers, is missing.
 */
internal object SimulatorDevices {

    private const val STAND = "skyfart_practice_device"
    private const val AGAIN_TICKS = 60

    /** Long enough to practice; *Next Phase* goes to the next device. */
    private const val SECONDS = 600

    private val SIMON_SPOT = Vec3(107.5, 120.0, 94.0)
    private val ALIGN_SPOT = Vec3(1.5, 120.0, 77.5)
    private val SHOOTER_SPOT = Vec3(63.5, 127.0, 35.5)

    private val on: Boolean get() = Simulator.run == Simulator.Run.DEVICES && mc.hasSingleplayerServer()

    val script = SimulatorRuns.Script(listOf("f7", "m7", "necron"), BlockPos(54, 128, 54), { level ->
        Arena.floor(level, 98..112, 119, 84..104, 8)
        Arena.floor(level, -3..12, 119, 70..84, 8)
        // Below the lowest targets; you stand on a small platform.
        Arena.floor(level, 54..78, 122, 28..48, 13)
    }, listOf(
        Simulator.Phase("Simon Says", SECONDS, SIMON_SPOT, -90f, 100) { SimonSays.place() },
        Simulator.Phase("Arrow Align", SECONDS, ALIGN_SPOT, 90f, 100) { Align.place() },
        Simulator.Phase("Sharp Shooter", SECONDS, SHOOTER_SPOT, 0f, 100) { Shooter.place() },
    ))

    fun init() {
        UseBlockCallback.EVENT.register { _, level, _, hit ->
            if (!level.isClientSide && on) SimonSays.press(hit.blockPos, level.getBlockState(hit.blockPos))
            InteractionResult.PASS
        }
        // In creative mode a left click would break the device.
        AttackBlockCallback.EVENT.register { _, _, _, _, _ -> if (on) InteractionResult.FAIL else InteractionResult.PASS }
        AttackEntityCallback.EVENT.register { _, _, _, entity, _ -> if (on && entity is ItemFrame) InteractionResult.FAIL else InteractionResult.PASS }
    }

    private fun set(pos: BlockPos, state: BlockState) = block(pos.x, pos.y, pos.z, state)
    private fun set(pos: BlockPos, block: Block) = set(pos, block.defaultBlockState())

    private fun stand(at: Vec3) = Simulator.stand("Inactive", at, STAND)

    /** Says so as Hypixel does, and gives the time. */
    private fun done(device: String, since: Long, again: () -> Unit) {
        Simulator.rename(STAND, "Active")
        say("$selfName completed a device! (1/7)")
        val seconds = ((System.currentTimeMillis() - since) / 1000.0).toFixed(2)
        mc.execute { modMessage("$device done in §f${seconds}s§7. It starts over in ${AGAIN_TICKS / 20} seconds.") }
        later(AGAIN_TICKS) {
            Simulator.rename(STAND, "Inactive")
            again()
        }
    }

    /**
     * The start button begins a round: the wall lights up one lamp after the other, then the buttons appear and have to
     * be pressed in that order. Every round has one lamp more. A wrong button ends it.
     */
    object SimonSays {
        private const val ROUNDS = 5
        private const val LAMP_ON = 6
        private const val LAMP_EVERY = 10
        private val START = BlockPos(110, 121, 91)
        private val buttons = (120..123).flatMap { y -> (92..95).map { z -> BlockPos(110, y, z) } }
        private val button = Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST)

        /** The buttons of the last round, in order. */
        private var order: List<BlockPos> = emptyList()

        /** Counts the tries, so that what an older one still had planned is left out. */
        private var attempt = 0
        private var pressed = 0
        private var since = 0L

        /** 0: waiting for the start button. */
        @Volatile var round = 0
            private set
        @Volatile var accepting = false
            private set

        /** What has to be pressed in this round. */
        val sequence: List<BlockPos> get() = order.take(round)

        fun place() {
            stand(Vec3(109.5, 121.0, 97.5))
            set(START.east(), Blocks.SMOOTH_STONE)
            set(START, button)
            idle()
        }

        private fun idle() {
            attempt++
            round = 0
            accepting = false
            for (pos in buttons) {
                set(pos, Blocks.AIR)
                set(pos.east(), Blocks.OBSIDIAN)
            }
        }

        fun press(pos: BlockPos, state: BlockState) {
            if (state.block != Blocks.STONE_BUTTON || state.getValue(BlockStateProperties.POWERED)) return
            if (pos == START) {
                idle()
                order = buttons.shuffled().take(ROUNDS)
                since = System.currentTimeMillis()
                return show(1)
            }
            if (!accepting || pos !in buttons) return
            if (pos != sequence[pressed]) {
                accepting = false
                mc.execute { modMessage("§cWrong button§7, press the start button again.") }
                return soon(5) { idle() }
            }
            if (++pressed < round) return
            accepting = false
            if (round < ROUNDS) return soon(LAMP_EVERY) { show(round + 1) }
            done("Simon Says", since) { idle() }
        }

        /** The button is still being pressed in this tick, and a new try must not be disturbed by an old one. */
        private fun soon(ticks: Int, run: () -> Unit) {
            val planned = attempt
            later(ticks) { if (planned == attempt) run() }
        }

        private fun show(next: Int) {
            round = next
            pressed = 0
            buttons.forEach { set(it, Blocks.AIR) }
            sequence.forEachIndexed { index, pos ->
                soon(LAMP_EVERY * (index + 1)) { set(pos.east(), Blocks.SEA_LANTERN) }
                soon(LAMP_EVERY * (index + 1) + LAMP_ON) { set(pos.east(), Blocks.OBSIDIAN) }
            }
            soon(LAMP_EVERY * (next + 2)) {
                buttons.forEach { set(it, button) }
                accepting = true
            }
        }
    }

    /** Item frames with arrows; every click turns one by an eighth. All have to point the way of one of Hypixel's patterns. */
    object Align {
        private const val SIZE = 5
        private val corner = BlockPos(-2, 120, 75)
        private var frames: Map<Int, ItemFrame> = emptyMap()
        private var solution: List<Int> = emptyList()
        private var since = 0L

        /** How many clicks each arrow still needs, as [ArrowAlign] should show it. */
        val needed: Map<Int, Int> get() = frames.mapValues { (index, frame) -> Math.floorMod(solution[index] - frame.rotation, 8) }.filterValues { it != 0 }

        fun place() {
            for (y in 119..125) for (z in 74..80) set(BlockPos(corner.x - 1, y, z), Blocks.SMOOTH_STONE)
            stand(Vec3(-1.5, 121.0, 73.0))
            Simulator.label("§fTurn the arrows. §7Arrow Align shows how many clicks each needs.", Vec3(-1.5, 125.8, 77.5))
            shuffle()
            check()
        }

        private fun shuffle() {
            frames.values.forEach { it.discard() }
            solution = ArrowAlign.possibleSolutions.random()
            frames = solution.withIndex().filter { it.value != -1 }.associate { (index, target) ->
                // Never right from the start.
                index to frame(corner.offset(0, index % SIZE, index / SIZE), (target + (1..7).random()) % 8)
            }
            since = System.currentTimeMillis()
        }

        private fun frame(pos: BlockPos, rotation: Int): ItemFrame {
            set(pos, Blocks.AIR)
            val frame = ItemFrame(level, pos, Direction.EAST)
            frame.setItem(ItemStack(Items.ARROW), false)
            frame.setRotation(rotation)
            frame.addTag(Simulator.TAG)
            level.addFreshEntity(frame)
            return frame
        }

        private fun check() {
            if (needed.isNotEmpty()) return later(1, ::check)
            done("Arrow Align", since) {
                shuffle()
                check()
            }
        }

        /** For the self-test: one click on every arrow that needs one. */
        fun click() = needed.keys.forEach { frames.getValue(it).interact(Simulator.player, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO) }
    }

    /** Stand on the plate and shoot the block that turns to emerald, nine times. Leaving the plate starts over. */
    object Shooter {
        private val plate = BlockPos.containing(SHOOTER_SPOT)
        private val blocks = ArrowsDevice.devicePositions
        private val off = Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE)

        /** Arrows sticking in or next to the wall. */
        private val wall = AABB(62.0, 124.0, 48.5, 71.0, 133.0, 52.5)
        private var left: List<BlockPos> = emptyList()
        private var since = 0L

        @Volatile var lit: BlockPos? = null
            private set

        fun place() {
            for (x in 62..70) for (y in 124..132) set(BlockPos(x, y, 51), Blocks.SMOOTH_STONE)
            set(plate, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE)
            stand(Vec3(60.5, 126.0, 38.5))
            Simulator.label("§fStand on the plate and shoot the emerald block", Vec3(66.5, 132.8, 49.5))
            TestItems.give(Simulator.player, TestItems.TestItem.TERMINATOR)
            reset()
            // The solver sees a block light up only if it was there before.
            later(10, ::tick)
        }

        private fun reset() {
            lit = null
            blocks.forEach { set(it, off) }
            mc.execute { ArrowsDevice.restart() }
        }

        private fun tick() {
            val player = Simulator.player
            val standing = player.y < plate.y + 1.5 && player.position().distanceToSqr(Vec3.atBottomCenterOf(plate)) < 2.25
            val arrows = level.getEntitiesOfClass(AbstractArrow::class.java, wall)
            val target = lit
            when {
                !standing -> if (target != null) {
                    mc.execute { modMessage("You left the plate, so it starts over.") }
                    reset()
                }
                target == null -> {
                    left = blocks.shuffled()
                    since = System.currentTimeMillis()
                    light()
                }
                arrows.any { AABB(target).inflate(0.3).contains(it.position()) } -> {
                    set(target, off)
                    left = left - target
                    if (left.isEmpty()) {
                        arrows.forEach { it.discard() }
                        lit = null
                        return done("Sharp Shooter", since) {
                            reset()
                            later(10, ::tick)
                        }
                    }
                    light()
                }
            }
            // One that missed must not count for the next block.
            arrows.filter { it.deltaMovement.lengthSqr() < 0.01 || it.z > 49.8 }.forEach { it.discard() }
            later(1, ::tick)
        }

        private fun light() {
            lit = left.first().also { set(it, Blocks.EMERALD_BLOCK) }
        }
    }
}
