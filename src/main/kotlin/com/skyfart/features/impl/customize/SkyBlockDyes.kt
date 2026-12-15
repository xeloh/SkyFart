package com.skyfart.features.impl.customize

import com.google.gson.JsonParser
import com.skyfart.SkyFart
import net.minecraft.world.item.ItemStack

/**
 * SkyBlock armor dyes: their names, colors and item icons, read from `assets/skyfart/dyes.json`. That file is made
 * from the NotEnoughUpdates item repository (MIT, see THIRD_PARTY_NOTICES.md). Animated dyes list every color of
 * their cycle.
 */
object SkyBlockDyes {

    /** @property skull the hash of the dye item's head texture on textures.minecraft.net */
    class Dye(val name: String, private val skull: String, val colors: IntArray) {
        val hex: Int get() = colors[0]
        val animated: Boolean get() = colors.size > 1
        val hexText: String get() = "#%06X".format(hex)

        /** The dye as it looks in SkyBlock menus: a player head with the dye's texture. */
        val icon: ItemStack by lazy { CustomItems.head(CustomItems.skullValue(skull).orEmpty()) }
    }

    val all: List<Dye> by lazy(::read)

    fun byName(name: String): Dye? = all.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /** How long an animated dye shows each color of its cycle; it fades to the next one. */
    private const val FRAME_MS = 100L

    /** The color a dye shows now. */
    fun colorNow(dye: Dye): Int {
        if (!dye.animated) return dye.hex
        val now = System.currentTimeMillis()
        val frame = now / FRAME_MS
        val from = dye.colors[(frame % dye.colors.size).toInt()]
        val to = dye.colors[((frame + 1) % dye.colors.size).toInt()]
        val t = (now % FRAME_MS) / FRAME_MS.toFloat()
        fun mix(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * t).toInt().coerceIn(0, 255) shl shift
        }
        return mix(16) or mix(8) or mix(0)
    }

    private fun read(): List<Dye> = runCatching {
        val stream = SkyBlockDyes::class.java.getResourceAsStream("/assets/${SkyFart.MOD_ID}/dyes.json") ?: error("dyes.json is missing")
        stream.reader().use { JsonParser.parseReader(it) }.asJsonArray.map { element ->
            val dye = element.asJsonObject
            Dye(
                dye.get("name").asString, dye.get("skull").asString,
                dye.get("colors").asString.split(' ').map { it.toInt(16) }.toIntArray(),
            )
        }
    }.onFailure { SkyFart.logger.error("Failed to read the SkyBlock dyes", it) }.getOrDefault(emptyList())
}
