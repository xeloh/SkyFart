package com.skyfart.features.impl.customize

import com.skyfart.SkyFart

/**
 * What every SkyBlock item looks like, by SkyBlock id, read from `assets/skyfart/skyblock_items.tsv`. That file is
 * made from the NotEnoughUpdates item repository (MIT, see THIRD_PARTY_NOTICES.md). Each line holds the id, the
 * vanilla item, the head texture hash or leather color, and the model in Hypixel's resource pack, separated by tabs;
 * empty columns at the end are left out.
 */
object SkyBlockItems {

    /**
     * @property type the vanilla item id, e.g. `minecraft:iron_sword`
     * @property skull the hash of a head's texture on textures.minecraft.net
     * @property color the default color of leather armor
     * @property model the item model in Hypixel's resource pack
     */
    class Look(val id: String, val type: String, val skull: String?, val color: Int?, val model: String?) {
        /** Newer items are plain paper under their SkyBlock texture, so there is no vanilla look to fall back to. */
        val needsModel: Boolean get() = model != null && type == "minecraft:paper"
    }

    private val looks: Map<String, Look> by lazy(::read)

    /** Names people use for the Wither armor sets, whose ids say `POWER_WITHER`, `WISE_WITHER` and so on. */
    private val SETS = mapOf("NECRON" to "POWER_WITHER", "STORM" to "WISE_WITHER", "GOLDOR" to "TANK_WITHER", "MAXOR" to "SPEED_WITHER")
    private val PIECES = listOf("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")

    private val aliases: Map<String, String> by lazy {
        SETS.flatMap { (name, id) -> PIECES.map { "${name}_$it" to "${id}_$it" } }
            .filter { (name, id) -> name !in looks && id in looks }.toMap()
    }

    /** Every id that [find] knows, sorted. */
    val ids: List<String> by lazy { (looks.keys + aliases.keys).sorted() }

    fun find(id: String): Look? {
        val key = id.trim().uppercase().replace(' ', '_')
        return looks[aliases[key] ?: key]
    }

    private fun read(): Map<String, Look> = runCatching {
        val stream = SkyBlockItems::class.java.getResourceAsStream("/assets/${SkyFart.MOD_ID}/skyblock_items.tsv") ?: error("skyblock_items.tsv is missing")
        stream.bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() }.map { line ->
                val columns = line.trimEnd().split('\t')
                val type = columns[1]
                val extra = columns.getOrNull(2)?.ifEmpty { null }
                Look(
                    columns[0], "minecraft:$type",
                    skull = extra?.takeIf { type == "player_head" },
                    color = extra?.takeIf { type != "player_head" }?.toInt(16),
                    // The pack's own namespace is shortened to a colon.
                    model = columns.getOrNull(3)?.let { if (it.startsWith(':')) "hypixel_skyblock$it" else it },
                )
            }.associateBy { it.id }
        }
    }.onFailure { SkyFart.logger.error("Failed to read the SkyBlock item list", it) }.getOrDefault(emptyMap())
}
