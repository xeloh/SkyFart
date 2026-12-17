package com.skyfart.dev

import com.mojang.serialization.Dynamic
import com.skyfart.SkyFart
import net.minecraft.SharedConstants
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.NbtUtils
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.BlockStateData
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.level.block.state.BlockState
import java.io.File
import kotlin.math.abs

/**
 * Your own copies of the maps for the [Simulator]: `.litematic` files (Litematica) and old `.schematic` ones (MCEdit,
 * WorldEdit before 1.13) in `config/skyfart/dev_schematics/`. SkyFart comes with none. The file's name says which map it
 * is (`t5`, `m7`, ...) and, with `@x,y,z`, where its lowest corner goes; see [find] and [read].
 *
 * Only the blocks are read: no entities, and chests and signs come without their contents.
 */
internal object Schematics {

    val folder: File get() = File(SkyFart.configDir, "dev_schematics").also { it.mkdirs() }

    private val cornerRegex = Regex("@(-?\\d{1,7}),(-?\\d{1,4}),(-?\\d{1,7})")

    /** More than this is no dungeon map, and would take all memory. */
    private const val MAX_BLOCKS = 24_000_000L
    private const val MAX_NBT = 1L shl 30

    /** A box of blocks: [states] goes through x, then z, then y, as numbers into [palette]. */
    class Region(val x: Int, val y: Int, val z: Int, val width: Int, val height: Int, val length: Int, val palette: Array<BlockState>, val states: IntArray)

    class Blueprint(val regions: List<Region>) {

        /** Places everything, in pieces, see [Arena]. */
        fun place(level: ServerLevel) {
            for (region in regions) {
                val pos = BlockPos.MutableBlockPos()
                val layer = region.width * region.length
                var index = 0
                Arena.add(level) {
                    pos.set(region.x + index % region.width, region.y + index / layer, region.z + index % layer / region.width)
                    Arena.set(level, pos, region.palette[region.states[index]])
                    ++index < region.states.size
                }
            }
        }
    }

    /** The first file whose name has one of [names] as a word, such as `m7`. */
    fun find(names: List<String>): File? = folder.listFiles().orEmpty().sortedBy { it.name }.firstOrNull { file ->
        file.isFile && file.extension.lowercase() in setOf("litematic", "schematic") &&
            file.nameWithoutExtension.lowercase().substringBefore('@').split(Regex("[^a-z0-9]+")).any { it in names }
    }

    /**
     * Reads [file] for its place in the world: the corner in its name (`m7@-8,0,-8.litematic`), else where it was copied
     * from if it says so (`.schematic` only), else with its middle at [center].
     */
    fun read(file: File, center: BlockPos): Blueprint {
        val root = NbtIo.readCompressed(file.toPath(), NbtAccounter.create(MAX_NBT))
        val corner = cornerRegex.find(file.name)?.destructured?.let { (x, y, z) -> BlockPos(x.toInt(), y.toInt(), z.toInt()) }
        val (regions, origin) = if (file.extension.equals("litematic", true)) litematic(root) to null else schematic(root)
        require(regions.isNotEmpty()) { "it has no blocks" }

        val min = BlockPos(regions.minOf { it.x }, regions.minOf { it.y }, regions.minOf { it.z })
        val max = BlockPos(regions.maxOf { it.x + it.width }, regions.maxOf { it.y + it.height }, regions.maxOf { it.z + it.length })
        val goal = corner ?: origin ?: center.offset((min.x - max.x) / 2, (min.y - max.y) / 2, (min.z - max.z) / 2)
        return Blueprint(regions.map {
            Region(it.x - min.x + goal.x, it.y - min.y + goal.y, it.z - min.z + goal.z, it.width, it.height, it.length, it.palette, it.states)
        })
    }

    private fun litematic(root: CompoundTag): List<Region> {
        val version = root.getIntOr("MinecraftDataVersion", FLATTENING)
        val regions = root.getCompoundOrEmpty("Regions")
        var total = 0L
        return regions.keySet().map { name ->
            val region = regions.getCompoundOrEmpty(name)
            val position = region.getCompoundOrEmpty("Position")
            val size = region.getCompoundOrEmpty("Size")
            // A negative size means the region goes from its position towards lower coordinates.
            fun start(axis: String) = position.getIntOr(axis, 0) + (size.getIntOr(axis, 0) + 1).coerceAtMost(0)
            fun length(axis: String) = abs(size.getIntOr(axis, 0))
            val volume = volume(length("x"), length("y"), length("z"))
            total += volume
            require(total <= MAX_BLOCKS) { "it is too large" }

            val palette = region.getListOrEmpty("BlockStatePalette").map { state(it, version) }.toTypedArray()
            val packed = region.getLongArray("BlockStates").orElseThrow { IllegalArgumentException("region \"$name\" has no blocks") }
            Region(start("x"), start("y"), start("z"), length("x"), length("y"), length("z"), palette, unpack(packed, palette.size, volume))
        }
    }

    /** Litematica's packing: every number directly after the last one, also across two longs. */
    private fun unpack(packed: LongArray, palette: Int, count: Int): IntArray {
        val bits = (32 - Integer.numberOfLeadingZeros(palette - 1)).coerceAtLeast(2)
        require(palette > 0 && packed.size.toLong() * 64 >= count.toLong() * bits) { "its blocks are damaged" }
        val mask = (1L shl bits) - 1
        return IntArray(count) { index ->
            val bit = index.toLong() * bits
            val long = (bit shr 6).toInt()
            val shift = (bit and 63).toInt()
            var value = packed[long] ushr shift
            if (shift + bits > 64) value = value or (packed[long + 1] shl (64 - shift))
            (value and mask).toInt().also { require(it < palette) { "its blocks are damaged" } }
        }
    }

    private fun schematic(root: CompoundTag): Pair<List<Region>, BlockPos?> {
        val width = root.getShortOr("Width", 0).toInt() and 0xFFFF
        val height = root.getShortOr("Height", 0).toInt() and 0xFFFF
        val length = root.getShortOr("Length", 0).toInt() and 0xFFFF
        val volume = volume(width, height, length)
        val ids = root.getByteArray("Blocks").orElseThrow { IllegalArgumentException("it is no MCEdit schematic") }
        val data = root.getByteArray("Data").orElseGet { ByteArray(volume) }
        val high = root.getByteArray("AddBlocks").orElseGet { ByteArray(0) }
        require(ids.size >= volume && data.size >= volume) { "its blocks are damaged" }

        val numbers = HashMap<Int, Int>()
        val palette = ArrayList<BlockState>()
        val states = IntArray(volume) { index ->
            val add = high.getOrNull(index shr 1)?.toInt()?.let { if (index and 1 == 0) it and 0xF else (it shr 4) and 0xF } ?: 0
            val id = (add shl 8) or (ids[index].toInt() and 0xFF)
            numbers.getOrPut((id shl 4) or (data[index].toInt() and 0xF)) {
                palette += state(BlockStateData.getTag((id shl 4) or (data[index].toInt() and 0xF)).convert(NbtOps.INSTANCE).value, FLATTENING)
                palette.lastIndex
            }
        }
        val origin = if ("WEOriginX" !in root.keySet()) null
        else BlockPos(root.getIntOr("WEOriginX", 0), root.getIntOr("WEOriginY", 0), root.getIntOr("WEOriginZ", 0))
        return listOf(Region(0, 0, 0, width, height, length, palette.toTypedArray(), states)) to origin
    }

    /** The version in which blocks got names instead of numbers. */
    private const val FLATTENING = 1452

    private fun volume(width: Int, height: Int, length: Int): Int {
        require(width > 0 && height > 0 && length > 0) { "it has no size" }
        val layer = width.toLong() * height
        require(layer <= MAX_BLOCKS && layer * length <= MAX_BLOCKS) { "it is too large" }
        return (layer * length).toInt()
    }

    /** A block as the game saved it in [version], with the names it has today. Unknown ones become air. */
    private fun state(tag: Tag, version: Int): BlockState {
        val current = SharedConstants.getCurrentVersion().dataVersion().version()
        val updated = if (version >= current) tag
        else DataFixers.getDataFixer().update(References.BLOCK_STATE, Dynamic(NbtOps.INSTANCE, tag), version, current).value
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK, updated as? CompoundTag ?: CompoundTag())
    }
}
