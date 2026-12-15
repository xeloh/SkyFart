package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.features.impl.customize.SkyBlockItems
import com.skyfart.utils.PlayerNames
import com.skyfart.utils.PlayerNames.NAME
import net.minecraft.ChatFormatting
import net.minecraft.core.registries.BuiltInRegistries
import kotlin.random.Random

/**
 * The names Streamer Mode shows instead of usernames: `SkyblockPlayer#0001` and so on, numbered in the order players
 * are first seen and kept until the game is closed. Players are found in the tab list, the world and chat; [Nicknames]
 * does the drawing. Written for SkyFart.
 */
object StreamerNames {

    /**
     * @property exact the username if only that spelling counts. Names made of letters alone could be a word somebody
     * types, so they are not matched in other upper and lower case.
     * @property word true for usernames that are also words of the game or of everyday English, such as `Diamond`. They
     * only count where a player's name stands, see [inNamePlace].
     * @property level the SkyBlock level shown for them, and [rank] the Hypixel rank ([StreamerTags]); made up, and kept
     * like the number is
     * @property slim whether they look like Alex rather than Steve ([StreamerSkins])
     */
    class Alias(val text: String, val exact: String?, val word: Boolean) {
        val level = Random.nextInt(1, StreamerTags.MAX_LEVEL + 1)
        val rank = StreamerTags.Rank.entries.random()
        val slim = Random.nextBoolean()
    }

    private val byName = LinkedHashMap<String, Alias>()

    /** Lowercase username to alias, of everyone seen so far. */
    val aliases: Map<String, Alias> get() = byName

    /** The alias of [name], which gets the next number if it is new. */
    fun aliasOf(name: String): Alias = byName.getOrPut(name.lowercase()) {
        val number = byName.size % 9999 + 1
        Alias("SkyblockPlayer#%04d".format(number), name.takeIf { it.all(Char::isLetter) }, isWord(name))
    }

    private fun learn(name: String): Boolean {
        if (name.length < 3 || !PlayerNames.isValid(name) || name.lowercase() in byName) return false
        aliasOf(name)
        return true
    }

    // --- finding players

    /** Any Hypixel rank with the space after it, for use inside patterns. */
    const val RANKS = """\[(?:VIP\+?|MVP\+{0,2}|YOUTUBE|PIG\+\+\+|GM|ADMIN|MOD|HELPER|OWNER|MCP|EVENTS|MOJANG|INNIT)] """

    /** `[MVP+] Name`, anywhere. */
    private val ranked = Regex("$RANKS$NAME\\b")

    /** `[312] Name`, `[312] ⚔ [MVP+] Name`: the SkyBlock level in chat and in the tab list. */
    private val leveled = Regex("\\[\\d{1,4}] (?:[^\\w\\s\\[]{1,3} )?(?:$RANKS)?$NAME\\b")

    /** Lines that name a player without rank or level. */
    private val unranked = listOf(
        Regex("^(?:Party|Guild|Officer|Co-op|Friend) > $NAME(?: \\[[^\\]]*])?(?:: | joined\\.| left\\.)"),
        Regex("^(?:From|To) $NAME: "),
        Regex("^(?:(?:Party|Dungeon) Finder > )?$NAME (?:has )?(?:joined|left) the (?:dungeon )?(?:party|group)"),
        Regex("^$NAME (?:has )?(?:invited|promoted|disbanded) "),
        Regex("^You have joined $NAME's? party!"),
        Regex("\\b$NAME ●"),
    )

    /** The player a line of SkyBlock's tab list is about (`[312] Name`), or null. */
    fun leveledIn(line: String): String? = if ('[' in line) leveled.find(plain(line))?.groupValues?.get(1) else null

    /** Adds everyone in the tab list and the world. True if somebody is new. */
    fun scan(): Boolean {
        var new = learn(mc.user.name)
        mc.connection?.onlinePlayers?.forEach { info ->
            // Version 4 ids are real accounts; NPCs and the lines of SkyBlock's tab list use others.
            if (info.profile.id.version() == 4) new = learn(info.profile.name) or new
            val line = info.tabListDisplayName?.string ?: return@forEach
            leveledIn(line)?.let { new = learn(it) or new }
        }
        mc.level?.players()?.forEach { if (it.uuid.version() == 4) new = learn(it.gameProfile.name) or new }
        return new
    }

    /** Adds the players a chat message names. True if somebody is new. */
    fun readChat(message: String): Boolean {
        var new = false
        for (line in plain(message).lines()) {
            for (pattern in listOf(ranked, leveled)) pattern.findAll(line).forEach { new = learn(it.groupValues[1]) or new }
            // Less certain, so no words here: "You left the party."
            for (pattern in unranked) pattern.findAll(line.trim()).forEach { match ->
                val name = match.groupValues[1]
                if (!isWord(name)) new = learn(name) or new
            }
        }
        return new
    }

    private fun plain(text: String): String = ChatFormatting.stripFormatting(text) ?: text

    // --- names that are words

    private val words: Set<String> by lazy {
        val found = HashSet<String>()
        SkyBlockItems.ids.forEach { id -> id.lowercase().split('_').let(found::addAll) }
        for (registry in listOf(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK, BuiltInRegistries.ENTITY_TYPE)) {
            registry.keySet().forEach { found += it.path.split('_') }
        }
        found += COMMON.split(' ')
        found
    }

    private fun isWord(name: String): Boolean = name.all(Char::isDigit) || name.lowercase() in words

    /** Whether the name from [start] until [end] stands after a rank, level or channel, or before a colon. */
    fun inNamePlace(text: String, start: Int, end: Int): Boolean {
        val before = plain(text.substring(0, start))
        if (before.endsWith("] ") || before.endsWith(" > ")) return true
        var i = end
        while (i + 1 < text.length && text[i] == '§') i += 2
        return i < text.length && text[i] == ':'
    }

    private const val COMMON = "the you your and for are was has have had his her she him they them this that these those with from not but can " +
        "will would could should all any some none one two three four five six seven eight nine ten who what when where why how which " +
        "yes yeah nah okay please thanks thank welcome hello hey hi bye good bad nice cool best better great new old big small fast slow " +
        "free sell sold buy price cost coins coin bits gems purse bank trade auction bazaar shop party guild friend friends player players " +
        "someone everyone anyone nobody server lobby island islands hub garden dungeon dungeons catacombs boss floor level skill skills " +
        "farming mining combat foraging fishing enchanting alchemy carpentry taming social slayer quest event events time date day night " +
        "spring summer autumn winter early late january february march april may june july august september october november december " +
        "health defense strength speed damage crit chance mana intelligence ferocity magic find pet pets luck power warning error note tip " +
        "click right left open close join joined leave back next page total info help menu profile active inactive ready none now today just " +
        "like love need want know think look here there more most less much many very only also than then out off over under again about " +
        "into get got give gave take took make made come came going gone see seen use used done let lets lol lmao bro man guys guy noob pro " +
        "minecraft hypixel skyblock mayor area visitors stash wardrobe collection recipe crafted rare epic legendary mythic common uncommon"
}
