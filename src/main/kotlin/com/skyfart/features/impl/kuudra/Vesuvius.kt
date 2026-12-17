/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.SkyFart.logger
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.clickgui.settings.impl.drawAtHud
import com.skyfart.dev.MockScreen
import com.skyfart.events.GuiEvent
import com.skyfart.events.ScreenCloseEvent
import com.skyfart.events.ScreenEvent
import com.skyfart.events.SetSlotEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.*
import com.skyfart.utils.render.text
import me.owdding.skyblockpv.api.ProfileAPI
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.*

object Vesuvius : Module(
    name = "Vesuvius Profit",
    category = Category.KUUDRA,
    description = "Enhances the Vesuvius chest menu with profit calculations and highlights."
) {
    private val hideClaimed by BooleanSetting("Hide Claimed", true, desc = "Hides chests that have already been claimed.")
    private val useSalvagePrices by BooleanSetting("Use Salvaged", false, desc = SALVAGE_DESCRIPTION)

    private val petLevel: Int by NumberSetting("Kuudra Pet Level", 0, 0..100, desc = "Level of your Kuudra pet, for its Crimson Essence bonus. 0: no pet. It counts without being summoned.")
    private val petRarity by SelectorSetting("Kuudra Pet Rarity", PetRarity.LEGENDARY, desc = "Epic and Legendary give 0.2% more Crimson Essence per level, Rare 0.15%.").withDependency { petLevel > 0 || petFromProfile }
    private val petFromProfile: Boolean by BooleanSetting("Pet from Profile", false, desc = "Reads the level and rarity from your SkyBlock profile, through the Profile Viewer's API, when you open a Kuudra chest. Uses the settings above if that does not work.")
    private val lavaLeechBonus by NumberSetting("Lava Leech Bonus", 0.0, 0.0..13.0, 0.05, desc = "The essence bonus from the Lava Leech Shard.", unit = "%")

    private val vesuviusHud by HUD("Vesuvius Chest HUD", "Displays all chest contents with prices, sorted by profit.", example = { drawOverlay(true) }) {}

    private val previewEnchantedBookRegex = Regex("^Enchanted Book \\(?([\\w ]+) (\\w+)\\)$")
    private val previewEssenceRegex = Regex("^(\\w+) Essence x(\\d+)$")
    private val shardRegex = Regex("^([A-Za-z' ]+) Shard(?: x(\\d+))?$")
    private val teethRegex = Regex("^Kuudra Teeth x(\\d+)$")
    private val pearlRegex = Regex("^Heavy Pearl x(\\d+)$")
    private val chestRegex = Regex("^((Free|Paid) Chest)|(Kuudra - .+)$")
    private val uselessLinesRegex = Regex("^Contents|Cost|Click to open!|FREE|Already opened!|Can't open another chest!|Paid Chest|")

    /** What *Use Salvaged* applies to, here and in the Kuudra Profit Tracker. Everything else keeps its market price. */
    const val SALVAGE_DESCRIPTION = "Values items at the Crimson Essence you get for salvaging them. Only applies to Kuudra Armor (Crimson, Terror, Aurora, Fervor), Aurora Staff, Hollow Wand and Molten Equipment."
    private val salvageStarredRegex = Regex("^(?:(?:Crimson|Terror|Aurora|Fervor) (?:Helmet|Chestplate|Leggings|Boots)|Aurora Staff|Hollow Wand)$")
    private val salvageMoltenRegex = Regex("^Molten (?:Necklace|Cloak|Belt|Bracelet)$")

    private val ultimateEnchants = setOf("Fatal Tempo", "Inferno")

    data class Key(val type: String, val coins: Int, val quantity: Int, val tier: Int)
    private data class ChestItem(val name: Component, val price: Double)
    private data class ChestData(val items: List<ChestItem>, val cost: Double, val profit: Double)

    private var currentChest: ChestData? = null

    init {
        on<GuiEvent.DrawTooltip> {
            if (vesuviusHud.enabled && title.matches(chestRegex) && currentChest != null) {
                guiGraphics.drawAtHud(vesuviusHud) { drawOverlay(false) }
            }
        }

        on<GuiEvent.RenderSlot> {
            if (hideClaimed && title.containsOneOf("Vesuvius", "Croesus") &&
                slot.item.hoverName.string == "Kuudra's Hollow" && slot.item.loreString.any { it == "No more chests to open!"}) cancel()
        }

        on<ScreenEvent.Open> {
            if (!screen.title.string.matches(chestRegex)) return@on
            PriceService.request()
            if (petFromProfile && screen !is MockScreen) readPet()
        }

        on<SetSlotEvent> {
            if (mc.gui.screen()?.title?.string?.matches(chestRegex) != true) return@on

            if (slotIndex == 31 && itemStack.item == Items.CHEST) handleKuudraChest(itemStack)
            if (slotIndex.equalsOneOf(13, 14) && itemStack.item == Items.PLAYER_HEAD) handleKuudraChest(itemStack)
        }

        on<ScreenCloseEvent> {
            currentChest = null
        }
    }

    private enum class PetRarity(val perLevel: Double) { RARE(0.15), EPIC(0.2), LEGENDARY(0.2) }

    /** Percent more Crimson Essence from a Kuudra pet, as in its *Crimson* perk. */
    @Volatile private var profileBonus: Double? = null
    private var profileRead = 0L

    internal fun petBonus(): Double = profileBonus?.takeIf { petFromProfile } ?: (petLevel * petRarity.perLevel)

    /** Looks up your best Kuudra pet, off-thread and at most every five minutes. Until it is there the settings count. */
    private fun readPet() {
        val now = System.currentTimeMillis()
        if (now - profileRead < 5 * 60_000) return
        profileRead = now
        ProfileAPI.getProfiles(mc.gameProfile, "kuudra pet", onError = { logger.warn("No Kuudra pet from the profile: ${it.message}") }) { profiles ->
            val pets = profiles.firstOrNull { it.selected }?.pets ?: return@getProfiles
            profileBonus = pets.filter { it.type == "KUUDRA" }
                .maxOfOrNull { pet -> pet.level * (PetRarity.entries.find { it.name == pet.tier }?.perLevel ?: 0.0) }
        }
    }

    /** The stars on an item. A master star replaces a normal one and counts as two. */
    fun starCount(component: Component): Int {
        var stars = 0
        component.visit({ style, str ->
            stars += str.count { it == '✪' } * if (style.color == TextColor.fromLegacyFormat(ChatFormatting.LIGHT_PURPLE)) 2 else 1
            Optional.empty<Unit>()
        }, Style.EMPTY)
        return stars
    }

    /** What an item in a Kuudra chest is worth, or null if it has no price. [salvage]: the Use Salvaged setting. */
    fun parseItemValue(component: Component, salvage: Boolean): Double? {
        val crimsonBonus = (1 + petBonus() / 100.0) * (1 + lavaLeechBonus / 100.0)

        val item = component.string.replace("✪", "").trim()

        if (salvage && salvageMoltenRegex.matches(item)) return (PriceService.price("ESSENCE_CRIMSON") ?: 0.0) * 600.0 * crimsonBonus

        previewEnchantedBookRegex.find(item)?.destructured?.let { (name, level) ->
            val ult = if (name in ultimateEnchants) "ULTIMATE_" else ""

            enchantReplacements[name]?.let { itemId -> return PriceService.price("$itemId-${romanToInt(level)}") }
            return PriceService.price("ENCHANTED_BOOK-$ult${name.uppercase().replace(" ", "_")}-${romanToInt(level)}")
        }

        previewEssenceRegex.find(item)?.destructured?.let { (name, quantity) ->
            val price = PriceService.price("ESSENCE_${name.uppercase()}") ?: return null
            return price * quantity.toDouble() * if (name.equals("Crimson", true)) crimsonBonus else 1.0
        }

        shardRegex.find(item)?.let { shard ->
            val price = PriceService.price("SHARD_${shard.groupValues[1].uppercase().replace(" ", "_")}") ?: 0.0
            return price * (shard.groupValues.getOrNull(2)?.toDoubleOrNull() ?: 1.0)
        }

        teethRegex.find(item)?.destructured?.let { (quantity) ->
            val price = PriceService.price("KUUDRA_TEETH") ?: 0.0
            return price * quantity.toDouble()
        }

        pearlRegex.find(item)?.destructured?.let { (quantity) ->
            val price = PriceService.price("HEAVY_PEARL") ?: 0.0
            return price * quantity.toDouble()
        }

        if (salvage && salvageStarredRegex.matches(item)) {
            val price = PriceService.price("ESSENCE_CRIMSON") ?: 0.0
            return price * starCountToEssence.getValue(starCount(component).coerceAtMost(7))
        }

        itemReplacements[item]?.let { itemId -> return PriceService.price(itemId) }

        return PriceService.price(item.uppercase().replace(" ", "_"))
    }

    fun getPriceOfKey(key: String): Double {
        keys.find { it.type == key }?.let {
            val material = minOf(PriceService.price("ENCHANTED_RED_SAND") ?: 0.0, PriceService.price("ENCHANTED_MYCELIUM") ?: 0.0)
            val star = (PriceService.price("CORRUPTED_NETHER_STAR") ?: 0.0)

            return it.coins + material * it.quantity + star * 2
        }
        return 0.0
    }

    private fun handleKuudraChest(item: ItemStack) {
        val chestItems = mutableListOf<ChestItem>()
        var profit = 0.0
        var chestCost = 0.0

        item.lore.forEach { component ->
            val string = component.string

            if (string.contains("Kuudra Key")) {
                chestCost = getPriceOfKey(string)
                return@forEach
            }

            if (string.matches(uselessLinesRegex)) return@forEach

            val price = parseItemValue(component, useSalvagePrices) ?: 0.0
            profit += price
            chestItems.add(ChestItem(component, price))
        }
        currentChest = ChestData(chestItems, chestCost, (profit - chestCost))
    }

    private fun GuiGraphicsExtractor.drawOverlay(isEditing: Boolean): Pair<Int, Int> {
        val dataToDisplay = if (isEditing) sampleChestData else currentChest
        var yOffset = 0
        val maxWidth = 251

        val cost = "%,.0f".format(dataToDisplay?.cost)
        val profit = "%,.0f".format(dataToDisplay?.profit)

        dataToDisplay?.items?.forEach { item ->
            val price = "%,.0f".format(item.price)

            text(mc.font,item.name, 0, yOffset, -1)
            text(price, maxWidth - mc.font.width(price), yOffset, Colors.MINECRAFT_GRAY)

            yOffset += 9
        }

        yOffset += 6
        text("§cKey Cost:", 0, yOffset)
        text(cost, maxWidth - mc.font.width(cost), yOffset, Colors.MINECRAFT_RED)
        yOffset += 12
        text("§aProfit:", 0, yOffset)
        text(profit, maxWidth - mc.font.width(profit), yOffset, Colors.MINECRAFT_GREEN)
        yOffset += 9

        return maxWidth to yOffset
    }

    val keys = listOf<Key>(
        Key("Kuudra Key", 155200, 2, 1),
        Key("Hot Kuudra Key", 310400, 4, 2),
        Key("Burning Kuudra Key", 582000, 16, 3),
        Key("Fiery Kuudra Key", 1164000, 40, 4),
        Key("Infernal Kuudra Key", 2328000, 80, 5)
    )

    private val itemReplacements = mapOf(
        "Hellstorm Wand" to "HELLSTORM_STAFF",
        "Aurora Staff" to "RUNIC_STAFF",
    )

    private val enchantReplacements = mapOf(
        "Vivacious Vitality" to "ENCHANTED_BOOK-FEROCIOUS_MANA",
        "Hardened Vitality" to "ENCHANTED_BOOK-HARDENED_MANA",
        "Strong Vitality" to "ENCHANTED_BOOK-STRONG_MANA",
        "Vampiric Vitality" to "ENCHANTED_BOOK-MANA_VAMPIRE",
    )

    private val starCountToEssence = mapOf(
        0 to 120.0,
        1 to 138.0,
        2 to 158.0,
        3 to 182.0,
        4 to 210.0,
        5 to 240.0,
        6 to 272.0,
        7 to 308.0
    )

    private val sampleChestData = ChestData(
        items = listOf(
            ChestItem(
                Component.literal("Fervor Helmet")
                    .withStyle(ChatFormatting.GOLD),
                748000.0
            ),
            ChestItem(
                Component.literal("Enchanted Book (").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("Ferocious Mana V").withStyle(ChatFormatting.LIGHT_PURPLE))
                    .append(Component.literal(")").withStyle(ChatFormatting.WHITE)),
                118500000.0
            ),
            ChestItem(
                Component.literal("Crimson Essence").withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(Component.literal(" x2000").withStyle(ChatFormatting.DARK_GRAY)),
                2420000.0
            ),
            ChestItem(
                Component.literal("Kuudra Teeth").withStyle(ChatFormatting.DARK_PURPLE)
                    .append(Component.literal(" x4").withStyle(ChatFormatting.DARK_GRAY)),
                35480.0
            ),
            ChestItem(
                Component.literal("Kraken Shard").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(" x2").withStyle(ChatFormatting.DARK_GRAY)),
                821226.0
            )
        ),
        cost = 3247000.0,
        profit = 118542706.0
    )
}
