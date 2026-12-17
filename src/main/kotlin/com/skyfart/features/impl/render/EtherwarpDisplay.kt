package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Color
import com.skyfart.utils.HeldKeys
import com.skyfart.utils.SuccessSound
import com.skyfart.utils.render.WorldRenderer
import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Pose
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.EmptyBlockGetter
import net.minecraft.world.level.block.AbstractBannerBlock
import net.minecraft.world.level.block.BasePressurePlateBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.BubbleColumnBlock
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.level.block.ComparatorBlock
import net.minecraft.world.level.block.FlowerPotBlock
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.LeverBlock
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.block.RedstoneTorchBlock
import net.minecraft.world.level.block.RepeaterBlock
import net.minecraft.world.level.block.SignBlock
import net.minecraft.world.level.block.SkullBlock
import net.minecraft.world.level.block.TripWireHookBlock
import net.minecraft.world.level.block.WallSkullBlock
import net.minecraft.world.level.block.piston.PistonHeadBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sign

/**
 * Shows where an Etherwarp will land while you hold an Etherwarp item (Aspect of the Void or End with Etherwarp
 * Merger, or the Etherwarp Conduit) and your Etherwarp key: green when the teleport works, red when it would fail.
 * Optionally plays the Etherwarp sound the moment you click instead of when the server answers.
 *
 * The ray walk and block rules are ported from Odin's Etherwarp module (BSD-3-Clause, Copyright (c) 2025, odtheking,
 * ray traversal credited there to Bloom); the module idea and the target box from DulkirMod-Fabric's
 * EtherwarpHighlight (MPL-2.0). The key option and the instant sound (as in LayBalt-QOL, The Unlicense) are added.
 * Display only: nothing is sent to the server.
 */
object EtherwarpDisplay : Module(
    name = "Etherwarp Display",
    category = Category.RENDER,
    description = "Shows where your Etherwarp will land, green if it works, red if not.",
) {
    enum class Style(private val label: String) {
        OUTLINE("Outline"), FILLED("Filled"), BOTH("Outline + Fill");
        override fun toString() = label
    }

    private val style by SelectorSetting("Box Style", Style.BOTH, desc = "Outline, fill or both.")
    private val validColor by ColorSetting("Valid Color", Color(85, 255, 85, 0.9f), allowAlpha = true, desc = "Box color when the Etherwarp works. Fills use a fainter copy.")
    private val showInvalid by BooleanSetting("Show Invalid", true, desc = "Also shows the box when the Etherwarp would fail.")
    private val invalidColor by ColorSetting("Invalid Color", Color(255, 85, 85, 0.9f), allowAlpha = true, desc = "Box color when the Etherwarp would fail.")
        .withDependency { showInvalid }
    private val thickness by NumberSetting("Thickness", 3f, 1.0..8.0, 0.5, desc = "Outline width in pixels.", unit = "px")
    private val fullBlock by BooleanSetting("Full Block", false, desc = "Always a 1x1x1 box instead of the block's shape.")
    private val throughWalls get() = optional("Through Walls")
    private val useSneakKey by BooleanSetting("Use Sneak Key", true, desc = "The Etherwarp key is your Sneak key, whatever it is bound to (toggle sneak works).")
    private val etherwarpKey = +KeybindSetting("Etherwarp Key", InputConstants.UNKNOWN, "Key that shows the preview when Use Sneak Key is off, e.g. a separate sneak key from another mod.")
        .withDependency { !useSneakKey }
    private val etherwarpSound by BooleanSetting("Etherwarp Sound", false, desc = "Plays the Etherwarp sound the moment you click on a valid spot, instead of waiting for the server.")

    private const val BASE_DISTANCE = 57.0
    private const val EYE_HEIGHT = 1.62
    private const val SNEAK_EYE_HEIGHT = 1.27
    private const val SWIM_EYE_HEIGHT = 0.4
    private const val ETHERWARP_PITCH = 0.53968257f
    private const val SUPPRESS_MS = 1500L
    private const val DEBOUNCE_MS = 150L

    data class Target(val valid: Boolean, val pos: BlockPos?, val state: BlockState?) {
        companion object {
            val NONE = Target(false, null, null)
        }
    }

    /** The last target computed while the preview was shown, for the self-test. */
    var lastTarget: Target = Target.NONE
        private set

    private var suppressServerSoundUntil = 0L
    private var lastPlayed = 0L

    init {
        WorldRenderer.onRender {
            if (!enabled) return@onRender
            val target = currentTarget()?.also { lastTarget = it } ?: return@onRender
            val pos = target.pos ?: return@onRender
            if (!target.valid && !showInvalid) return@onRender
            val box = if (fullBlock) AABB(pos) else target.state?.let { shapeBox(it, pos) } ?: AABB(pos)
            val color = if (target.valid) validColor else invalidColor
            if (style != Style.OUTLINE) filledBox(box, Color(color.rgba, color.alphaFloat * 0.3f), throughWalls)
            if (style != Style.FILLED) wireBox(box, color, thickness, throughWalls)
        }
        UseItemCallback.EVENT.register { _, level, _ ->
            if (level.isClientSide) onUse()
            InteractionResult.PASS
        }
        UseBlockCallback.EVENT.register { _, level, _, _ ->
            if (level.isClientSide) onUse()
            InteractionResult.PASS
        }
    }

    private fun shapeBox(state: BlockState, pos: BlockPos): AABB? {
        val shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
        return if (shape.isEmpty) null else shape.bounds().move(pos)
    }

    /** The custom data of an Etherwarp item in the main hand, or null. */
    private fun etherwarpData(stack: ItemStack): CompoundTag? {
        val tag = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: return null
        return tag.takeIf { it.getIntOr("ethermerge", 0) == 1 || it.getStringOr("id", "") == "ETHERWARP_CONDUIT" }
    }

    private fun keyHeld(): Boolean = if (useSneakKey) mc.options.keyShift.isDown else HeldKeys.isDown(etherwarpKey.boundKey)

    /** The Etherwarp target now, or null when the preview is not shown. */
    private fun currentTarget(): Target? {
        if (mc.gui.screen() != null) return null
        val player = mc.player ?: return null
        val data = etherwarpData(player.mainHandItem) ?: return null
        val conduit = data.getStringOr("id", "") == "ETHERWARP_CONDUIT"
        if (!conduit && !keyHeld()) return null
        val distance = BASE_DISTANCE + data.getIntOr("tuned_transmission", 0)
        val start = eyePosition() ?: return null
        return traverse(start, start.add(player.lookAngle.scale(distance)))
    }

    private fun eyePosition(): Vec3? {
        val player = mc.player ?: return null
        val eyeHeight = when {
            player.pose == Pose.SWIMMING -> SWIM_EYE_HEIGHT
            player.isCrouching -> SNEAK_EYE_HEIGHT
            else -> EYE_HEIGHT
        }
        return player.position().add(0.0, eyeHeight, 0.0)
    }

    /** Where an Etherwarp with the held item would land, or null if it would not work. For Dungeon Waypoints. */
    internal fun etherwarpTarget(): BlockPos? {
        val data = etherwarpData(mc.player?.mainHandItem ?: return null) ?: return null
        val start = eyePosition() ?: return null
        val end = start.add((mc.player ?: return null).lookAngle.scale(BASE_DISTANCE + data.getIntOr("tuned_transmission", 0)))
        return traverse(start, end).takeIf { it.valid }?.pos
    }

    /** The first solid block within [distance], or the air block at its end. For the waypoint editor. */
    internal fun blockAtLook(distance: Double): BlockPos? {
        val start = eyePosition() ?: return null
        val end = start.add((mc.player ?: return null).lookAngle.scale(distance))
        return traverse(start, end).pos ?: BlockPos.containing(end)
    }

    private fun onUse() {
        if (!enabled || !etherwarpSound) return
        val player = mc.player ?: return
        val data = etherwarpData(player.mainHandItem) ?: return
        // The server only Etherwarps while you really sneak (the Conduit always does).
        if (data.getStringOr("id", "") != "ETHERWARP_CONDUIT" && !player.isShiftKeyDown) return
        val now = System.currentTimeMillis()
        if (now - lastPlayed < DEBOUNCE_MS) return // one click can fire both use callbacks
        if (currentTarget()?.valid != true) return
        SuccessSound.play()
        lastPlayed = now
        suppressServerSoundUntil = now + SUPPRESS_MS
    }

    /** Drops the server's Etherwarp sound right after SkyFart already played it (`ClientPacketListenerMixin`). */
    @JvmStatic
    fun cancelSound(packet: ClientboundSoundPacket): Boolean {
        if (System.currentTimeMillis() > suppressServerSoundUntil) return false
        if (packet.sound.value() != SoundEvents.ENDER_DRAGON_HURT || packet.pitch != ETHERWARP_PITCH) return false
        suppressServerSoundUntil = 0L
        return true
    }

    // --- ray walk (Odin)

    /** Walks the blocks from [start] to [end] and returns the first solid one, and whether you can stand on it. */
    private fun traverse(start: Vec3, end: Vec3): Target {
        val level = mc.level ?: return Target.NONE
        val dirX = end.x - start.x
        val dirY = end.y - start.y
        val dirZ = end.z - start.z

        var x = floor(start.x).toInt()
        var y = floor(start.y).toInt()
        var z = floor(start.z).toInt()

        val stepX = sign(dirX).toInt()
        val stepY = sign(dirY).toInt()
        val stepZ = sign(dirZ).toInt()

        val tDeltaX = abs(1.0 / dirX)
        val tDeltaY = abs(1.0 / dirY)
        val tDeltaZ = abs(1.0 / dirZ)

        var tMaxX = (if (stepX < 0) start.x - x else x + 1 - start.x) * tDeltaX
        var tMaxY = (if (stepY < 0) start.y - y else y + 1 - start.y) * tDeltaY
        var tMaxZ = (if (stepZ < 0) start.z - z else z + 1 - start.z) * tDeltaZ

        var remaining = abs(floor(end.x).toInt() - x) + abs(floor(end.y).toInt() - y) + abs(floor(end.z).toInt() - z)

        val pos = BlockPos.MutableBlockPos()
        while (true) {
            val chunk = level.chunkSource.getChunkNow(x shr 4, z shr 4) ?: return Target.NONE
            val state = chunk.getBlockState(pos.set(x, y, z))
            val flags = flagsOf(state)

            if (flags and PASSABLE == 0) {
                val feetY = y + (flags ushr STAND_OFFSET_SHIFT)
                val clear = !chunk.obstructs(BlockPos(x, feetY, z)) && !chunk.obstructs(BlockPos(x, feetY + 1, z))
                return Target(clear, pos.immutable(), state)
            }

            if (remaining-- == 0) return if (flags and AIR != 0) Target.NONE else Target(false, pos.immutable(), state)

            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                tMaxX += tDeltaX
                x += stepX
            } else if (tMaxY <= tMaxZ) {
                tMaxY += tDeltaY
                y += stepY
            } else {
                tMaxZ += tDeltaZ
                z += stepZ
            }
        }
    }

    private fun LevelChunk.obstructs(pos: BlockPos): Boolean = flagsOf(getBlockState(pos)) and OBSTRUCTS != 0
    private fun flagsOf(state: BlockState): Int = blockFlags[Block.getId(state)]

    private const val STAND_OFFSET_SHIFT = 3
    private const val OBSTRUCTS = 4
    private const val PASSABLE = 2
    private const val AIR = 1

    /** How Etherwarp treats each block state: air, passable (the ray goes through), blocks your feet, stand height. */
    private fun computeFlags(state: BlockState): Int {
        val block = state.block
        val collision = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)

        val noHitbox = block is SignBlock || block is AbstractBannerBlock || block is TripWireHookBlock || block is BasePressurePlateBlock
        val passable = !noHitbox && when (block) {
            is ButtonBlock, is SkullBlock, is WallSkullBlock, is LadderBlock,
            is BubbleColumnBlock, is FlowerPotBlock, is PistonHeadBlock, is LeverBlock,
            is NetherWartBlock, is ComparatorBlock, is RedstoneTorchBlock, is RepeaterBlock -> true
            else -> collision.isEmpty
        }
        val blocksFeet = when (block) {
            is SkullBlock, is WallSkullBlock, is ComparatorBlock, is RepeaterBlock, is FlowerPotBlock, is LadderBlock -> true
            else -> false
        }
        val standOffset = max(1, ceil(collision.max(Direction.Axis.Y)).toInt())

        return (standOffset shl STAND_OFFSET_SHIFT) or
            (if (state.isAir) AIR else 0) or
            (if (passable) PASSABLE else 0) or
            (if ((!passable && !noHitbox) || blocksFeet) OBSTRUCTS else 0)
    }

    private val blockFlags: IntArray by lazy {
        IntArray(Block.BLOCK_STATE_REGISTRY.size()) { id -> Block.BLOCK_STATE_REGISTRY.byId(id)?.let(::computeFlags) ?: 0 }
    }
}
