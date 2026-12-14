package com.skyfart.utils.skyblock

import com.google.common.cache.CacheBuilder
import com.google.gson.JsonParser
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData

/**
 * What SkyFart reads from a SkyBlock item's custom data (Hypixel's former `ExtraAttributes`).
 *
 * The way the SkyBlock id and the price keys are derived (pets from `petInfo`, books from `enchantments`, runes from
 * `runes`, potions from `potion`/`potion_level`/`enhanced`) follows the item parsing of LayBalt-QOL (credited in
 * THIRD_PARTY_NOTICES.md); the code is SkyFart's own.
 *
 * @property id the SkyBlock id, e.g. `HYPERION`, or null for an item without one
 * @property uuid the item's unique id, which only non-stackable items have
 * @property lowestBinKey key in the lowest-BIN data, e.g. `ENCHANTED_BOOK-SHARPNESS-6` or `PET-ENDER_DRAGON-LEGENDARY`
 * @property bazaarKey key in the Bazaar data, e.g. `ENCHANTMENT_SHARPNESS_6`
 * @property legacyBinKey key in the older NEU/Moulberry format, e.g. `SHARPNESS;6` or `ENDER_DRAGON;4`
 */
class SkyBlockItem(
    val id: String,
    val uuid: String?,
    val starred: Boolean,
    val recombobulated: Boolean,
    val lowestBinKey: String,
    val bazaarKey: String,
    val legacyBinKey: String,
) {
    companion object {
        private val NONE = SkyBlockItem("", null, false, false, "", "", "")
        private val TIERS = listOf("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC")

        /** Custom data is immutable and shared between stacks, so the parsed result is cached per instance. */
        private val cache = CacheBuilder.newBuilder().weakKeys().maximumSize(4096).build<CustomData, SkyBlockItem>()

        /** The SkyBlock data of [stack], or null if it is empty or has no SkyBlock id. */
        @JvmStatic
        fun of(stack: ItemStack?): SkyBlockItem? {
            if (stack == null || stack.isEmpty) return null
            val data = stack.get(DataComponents.CUSTOM_DATA) ?: return null
            return cache.get(data) { parse(data.copyTag()) }.takeIf { it !== NONE }
        }

        /** Parses SkyBlock data from a custom data tag. */
        fun parse(tag: CompoundTag): SkyBlockItem {
            val id = tag.getStringOr("id", "").ifEmpty { return NONE }.replace(':', '-')
            val uuid = tag.getStringOr("uuid", "").ifEmpty { null }
            val starred = tag.getIntOr("upgrade_level", 0) > 0 || tag.getIntOr("dungeon_item_level", 0) > 0
            val recombobulated = tag.getIntOr("rarity_upgrades", 0) > 0

            var lowestBin = id
            var bazaar = id
            var legacy = id
            when (id) {
                "ENCHANTED_BOOK" -> single(tag.getCompoundOrEmpty("enchantments"))?.let { (name, level) ->
                    lowestBin = "ENCHANTED_BOOK-$name-$level"
                    bazaar = "ENCHANTMENT_${name}_$level"
                    legacy = "$name;$level"
                }
                "PET" -> petKeys(tag.getStringOr("petInfo", ""))?.let { (type, tier) ->
                    lowestBin = "PET-$type-$tier"
                    bazaar = lowestBin
                    legacy = "$type;${TIERS.indexOf(tier).coerceAtLeast(0)}"
                }
                "RUNE", "UNIQUE_RUNE" -> single(tag.getCompoundOrEmpty("runes"))?.let { (name, level) ->
                    lowestBin = "RUNE-$name-$level"
                    bazaar = lowestBin
                    legacy = "${name}_RUNE;$level"
                }
                "POTION" -> tag.getStringOr("potion", "").ifEmpty { null }?.let { potion ->
                    val level = tag.getIntOr("potion_level", 0)
                    val enhanced = if (tag.getIntOr("enhanced", 0) > 0 || tag.getStringOr("enhanced", "") == "true") "-ENHANCED" else ""
                    lowestBin = "POTION-${potion.uppercase()}-$level$enhanced"
                    bazaar = lowestBin
                    legacy = lowestBin
                }
            }
            return SkyBlockItem(id, uuid, starred, recombobulated, lowestBin, bazaar, legacy)
        }

        /** The only entry of a compound such as `{sharpness: 6}`, as `SHARPNESS` to 6. */
        private fun single(compound: CompoundTag): Pair<String, Int>? {
            val key = compound.keySet().singleOrNull() ?: return null
            return key.uppercase() to compound.getIntOr(key, 0)
        }

        /** Type and tier from the `petInfo` JSON string. */
        private fun petKeys(json: String): Pair<String, String>? = runCatching {
            val info = JsonParser.parseString(json).asJsonObject
            info.get("type").asString to info.get("tier").asString
        }.getOrNull()
    }
}
