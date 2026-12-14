package com.skyfart.features.impl.chat

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.ChatFormatting
import java.io.File

/**
 * Hides chat spam: preset filters in four groups, each on its own toggle, plus your own text filters
 * (`/sf filter "text"`). Everything is edited in the Chat Bloat menu (`/sf bloat`) and saved in
 * `config/skyfart/chat_bloat.json`.
 *
 * Presets match the whole message without formatting codes; custom filters hide any message that contains their
 * text (case-sensitive). The regexes are SkyFart's own.
 */
object ChatBloat : Module(
    name = "Chat Bloat",
    category = Category.CHAT,
    description = "Hides chat spam: ability hits, dungeon and NPC chatter, procs and your own text filters. Edit them with /sf bloat.",
    toggled = true,
) {
    private val openMenu by ActionSetting("Open Bloat Menu", desc = "Opens the Chat Bloat menu (also /sf bloat).") { open() }
    private val menuKey = +KeybindSetting("Menu Key", InputConstants.UNKNOWN, "Opens the Chat Bloat menu.").onPress { open() }

    class Preset(
        val id: String,
        val group: String,
        val name: String,
        val description: String,
        val default: Boolean,
        patterns: List<String>,
    ) {
        val regexes = patterns.map(::Regex)
        fun matches(text: String) = regexes.any { it.matches(text) }
    }

    class CustomFilter(val text: String, var enabled: Boolean)

    const val ABILITIES = "Item Ability Casts & Cooldown/Mana Alerts"
    const val DUNGEONS = "Dungeons & NPC Dialogue"
    const val PETS = "Pets, Combos & Healing"
    const val PROCS = "Fishing, Mining & Skill Procs"
    const val CUSTOM = "Custom Filters"

    val groups = listOf(ABILITIES, DUNGEONS, PETS, PROCS)

    private fun hits(ability: String) = """^Your $ability hit \d+ enem(?:y|ies) for [\d,.]+ damage\.$"""

    val presets: List<Preset> = listOf(
        Preset("implosion", ABILITIES, "Implosion", "Your Implosion hit ... damage.", true, listOf(hits("Implosion"))),
        Preset("molten_wave", ABILITIES, "Midas Staff", "Your Molten Wave hit ... damage.", true, listOf(hits("Molten Wave"))),
        Preset("guided_bat", ABILITIES, "Spirit Sceptre", "Your Guided Bat hit ... damage.", true, listOf(hits("Guided Bat"))),
        Preset("giants_slam", ABILITIES, "Giant's Sword", "Your Giant's Slam hit ... damage.", true, listOf(hits("Giant's Slam"))),
        Preset("throw", ABILITIES, "Livid Dagger", "Your Throw hit ... damage.", true, listOf(hits("Throw"))),
        Preset("rising_sun", ABILITIES, "Staff of the Rising Sun", "Your Rising Sun hit ... damage.", true, listOf(hits("Rising Sun"))),
        Preset("ability_cooldown", ABILITIES, "Ability Cooldown", "This ability is on cooldown for Ns.", true,
            listOf("""^This ability is on cooldown for [\d.]+s\.$""")),
        Preset("no_mana", ABILITIES, "Not Enough Mana", "You do not have enough mana to do this!", true,
            listOf("""^You do not have enough mana to do this!$""")),
        Preset("blocks_in_way", ABILITIES, "Blocks in the Way", "There are blocks in the way!", true,
            listOf("""^There are blocks in the way!$""")),
        Preset("item_cooldown", ABILITIES, "Item Cooldown Notices", "Your <item> is now on cooldown!", true,
            listOf("""^Your .+ is now on cooldown!$""")),

        Preset("blessings", DUNGEONS, "Dungeon Blessings", "Blessing finds and pickups, and the stat lines they grant.", true, listOf(
            """^DUNGEON BUFF! .+ found a Blessing of .+!(?: \(.*\))?$""",
            """^A Blessing of .+ was picked up!$""",
            """^\s*(?:Also )?[Gg]ranted you .+$""",
        )),
        Preset("dungeon_pickups", DUNGEONS, "Dungeon Pickups", "Wither/Blood Keys, Superboom TNT and Revive Stones you pick up.", true, listOf(
            """^You picked up an? (?:Wither|Blood) Key!$""",
            """^You picked up \d+ Superboom TNT!$""",
            """^You picked up an? Revive Stone!$""",
        )),
        Preset("mort", DUNGEONS, "Mort Dialogue", "[NPC] Mort: ...", true, listOf("""^\[NPC] Mort: .+$""")),
        Preset("oruo", DUNGEONS, "Oruo Trivia Dialogue", "[NPC] Oruo the Omniscient: ...", true, listOf("""^\[NPC] Oruo the Omniscient: .+$""")),
        Preset("boss", DUNGEONS, "Boss Dialogue", "[BOSS] ...: ... Off by default: hiding boss chat also hides cues such as Watcher and Necron phase lines.", false,
            listOf("""^\[BOSS] .+?: .+$""")),
        Preset("essence", DUNGEONS, "Essence Unlocks", "UNLOCKED! You unlocked N Wither/Undead Essence!", true,
            listOf("""^UNLOCKED! You unlocked \d+ (?:Wither|Undead) Essence!$""")),

        Preset("autopet", PETS, "Autopet Rule Triggers", "Autopet equipped your [Lvl N] ...! VIEW RULE", true,
            listOf("""^Autopet equipped your \[Lvl \d+] .+! VIEW RULE$""")),
        Preset("kill_combo", PETS, "Kill Combos", "+N Kill Combo ... and Your Kill Combo has expired!", true, listOf(
            """^\+\d+ Kill Combo.*$""",
            """^Your Kill Combo has expired!.*$""",
        )),
        Preset("healing", PETS, "Healing Messages", "You healed ... / ... healed you for N health!", true, listOf(
            """^You healed .+ for [\d,.]+ health!$""",
            """^.+ healed you for [\d,.]+ health!$""",
        )),

        Preset("blessing_enchant", PROCS, "Fishing Blessing Enchant", "Your Blessing enchant gave you double drops!", true,
            listOf("""^Your Blessing enchant (?:gave|got) you double drops!$""")),
        Preset("bait", PROCS, "Fishing Bait Consumption", "Your ... Bait was consumed!", true, listOf("""^Your .+ Bait was consumed!$""")),
        Preset("good_catch", PROCS, "Good Catch & Common Sea Creatures", "GOOD CATCH! and spawn lines of common sea creatures; rare ones stay visible.", true, listOf(
            """^GOOD CATCH! You found .+$""",
            """^A Squid appeared\.$""",
            """^You caught a Sea Walker\.$""",
            """^You stumbled upon a Sea Guardian\.$""",
            """^You reeled in a Sea Archer\.$""",
            """^Huh\? A Catfish!$""",
            """^Gross! A Sea Leech!$""",
        )),
        Preset("compact", PROCS, "Mining Compact Enchant", "COMPACT! You found an Enchanted ...", true, listOf("""^COMPACT! You found an? Enchanted .+$""")),
        Preset("pickaxe_ability", PROCS, "Mining Pickaxe Abilities", "You used your / Your ... Pickaxe Ability ...", true,
            listOf("""^(?:You used your|Your) .+ Pickaxe Ability.*$""")),
        Preset("profile_info", PROCS, "Profile & Server Join Info", "You are playing on profile: ... and Profile ID: ...", true, listOf(
            """^You are playing on profile: .+$""",
            """^Profile ID: [a-f0-9-]+$""",
        )),
    )

    private val presetState = HashMap<String, Boolean>()
    val customFilters = ArrayList<CustomFilter>()

    /** Messages hidden since start, for the menu header. */
    var hiddenCount = 0
        private set

    private val file = File(SkyFart.configDir, "chat_bloat.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    init {
        load()
        ClientReceiveMessageEvents.ALLOW_GAME.register { message, overlay -> overlay || !shouldHide(message.string) }
        ClientReceiveMessageEvents.ALLOW_CHAT.register { message, _, _, _, _ -> !shouldHide(message.string) }
    }

    fun open() = SkyFart.openScreen(ChatBloatScreen)

    fun isEnabled(preset: Preset): Boolean = presetState[preset.id] ?: preset.default

    fun setEnabled(preset: Preset, enabled: Boolean) {
        presetState[preset.id] = enabled
        save()
    }

    fun setEnabled(filter: CustomFilter, enabled: Boolean) {
        filter.enabled = enabled
        save()
    }

    /** True if [message] should not be shown. */
    fun shouldHide(message: String): Boolean {
        if (!enabled) return false
        val plain = ChatFormatting.stripFormatting(message)?.trim() ?: return false
        if (plain.isEmpty()) return false
        val hide = customFilters.any { it.enabled && plain.contains(it.text) } ||
            presets.any { isEnabled(it) && it.matches(plain) }
        if (hide) hiddenCount++
        return hide
    }

    // --- /sf filter

    sealed interface FilterResult {
        data class Added(val filter: CustomFilter) : FilterResult
        data class ToggledCustom(val filter: CustomFilter) : FilterResult
        data class ToggledPreset(val preset: Preset, val enabled: Boolean) : FilterResult
    }

    /** The preset this text names or matches, if any. */
    fun presetFor(text: String): Preset? {
        val plain = ChatFormatting.stripFormatting(text)?.trim() ?: return null
        return presets.firstOrNull { it.name.equals(plain, true) || it.id.equals(plain, true) } ?: presets.firstOrNull { it.matches(plain) }
    }

    /** Adds a custom filter, or toggles it (or the preset it names or matches) if it already exists. */
    fun addOrToggle(text: String): FilterResult {
        customFilters.firstOrNull { it.text == text }?.let { existing ->
            setEnabled(existing, !existing.enabled)
            return FilterResult.ToggledCustom(existing)
        }
        presetFor(text)?.let { preset ->
            val now = !isEnabled(preset)
            setEnabled(preset, now)
            return FilterResult.ToggledPreset(preset, now)
        }
        val filter = CustomFilter(text, true)
        customFilters += filter
        save()
        return FilterResult.Added(filter)
    }

    fun remove(text: String): Boolean = customFilters.removeIf { it.text == text }.also { if (it) save() }

    fun remove(filter: CustomFilter) {
        customFilters.remove(filter)
        save()
    }

    fun clearCustom(): Int = customFilters.size.also {
        customFilters.clear()
        save()
    }

    fun announce(result: FilterResult) = when (result) {
        is FilterResult.Added -> modMessage("§fAdded filter §7\"${result.filter.text}\"§f. Messages containing it are hidden.")
        is FilterResult.ToggledCustom -> modMessage("§7Filter §f\"${result.filter.text}\"§7 is now ${if (result.filter.enabled) "§fon" else "§7off"}§7.")
        is FilterResult.ToggledPreset -> modMessage("§7Preset §f${result.preset.name}§7 is now ${if (result.enabled) "§fon" else "§7off"}§7.")
    }

    // --- storage

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            json.getAsJsonObject("presets")?.entrySet()?.forEach { (id, value) ->
                if (value.isJsonPrimitive) presetState[id] = value.asBoolean
            }
            json.getAsJsonArray("custom")?.forEach { element ->
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val text = obj.get("text")?.asString?.takeIf { it.isNotEmpty() } ?: return@forEach
                if (customFilters.none { it.text == text }) customFilters += CustomFilter(text, obj.get("enabled")?.asBoolean ?: true)
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            json.add("presets", JsonObject().apply { presets.forEach { addProperty(it.id, isEnabled(it)) } })
            json.add("custom", JsonArray().apply {
                customFilters.forEach { add(JsonObject().apply { addProperty("text", it.text); addProperty("enabled", it.enabled) }) }
            })
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
