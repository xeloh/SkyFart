package com.skyfart.utils.skyblock

import com.skyfart.utils.loreString
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.item.ItemStack
import tech.thatgravyboat.skyblockapi.api.remote.api.SimpleItemAPI

/**
 * What is stored in an open sack, read from its menu: the lore says how much of an item there is ("Stored: 1,234/20.2k"),
 * or for gemstones how much of each quality ("Rough: 1,234"). The number on the item itself means nothing.
 *
 * Items in a sack menu do not always carry their SkyBlock id. Then it is looked up by name, in SkyBlockAPI's item list.
 */
object SackContents {
    /** @property key Bazaar product or lowest-BIN key */
    class Stored(val key: String, val name: String, val count: Long)

    private val title = Regex("^(?:.+ )?Sack(?: \\(\\d+/\\d+\\))?$")
    private val stored = Regex("^Stored: ([\\d.,]+[kKmMbB]?)\\s*/.*$")
    private val quality = Regex("^(Rough|Flawed|Fine|Flawless|Perfect): ([\\d.,]+[kKmMbB]?)(?: .*)?$")
    private val gemstone = Regex("(\\w+) Gemstones?$")

    private val ids = HashMap<String, String>()

    fun isSack(screen: Screen): Boolean = title.matches(ChatFormatting.stripFormatting(screen.title.string)?.trim().orEmpty())

    /** The items stored behind [stack] in a sack menu: none for its buttons, up to five for a gemstone. */
    fun of(stack: ItemStack): List<Stored> {
        if (stack.isEmpty) return emptyList()
        val lore = stack.loreString.map { ChatFormatting.stripFormatting(it)?.trim().orEmpty() }
        val name = ChatFormatting.stripFormatting(stack.hoverName.string)?.trim().orEmpty()

        val gem = gemstone.find(name)?.groupValues?.get(1)
        if (gem != null) return lore.mapNotNull { line ->
            val (tier, amount) = quality.find(line)?.destructured ?: return@mapNotNull null
            number(amount).takeIf { it > 0 }?.let { Stored("${tier.uppercase()}_${gem.uppercase()}_GEM", "$tier $gem", it) }
        }

        val count = number(lore.firstNotNullOfOrNull { stored.find(it) }?.groupValues?.get(1) ?: return emptyList())
        if (count <= 0) return emptyList()
        val item = SkyBlockItem.of(stack)
        val key = item?.bazaarKey ?: idOf(name) ?: return emptyList()
        return listOf(Stored(key, name, count))
    }

    private fun idOf(name: String): String? {
        ids[name]?.let { return it }
        // Null until SkyBlockAPI has loaded its list, so a miss is not kept.
        return runCatching { SimpleItemAPI.findIdByName(name)?.cleanId?.uppercase() }.getOrNull()?.also { ids[name] = it }
    }

    /** `1,234`, `20.2k` */
    internal fun number(text: String): Long {
        val factor = when (text.last().lowercaseChar()) {
            'k' -> 1e3
            'm' -> 1e6
            'b' -> 1e9
            else -> 1.0
        }
        return ((text.trimEnd('k', 'K', 'm', 'M', 'b', 'B').replace(",", "").toDoubleOrNull() ?: 0.0) * factor).toLong()
    }
}
