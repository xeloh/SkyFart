package com.skyfart.features.impl.misc

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Client-side nicknames: your own name and other players' names are shown as a nickname of your choice wherever
 * text is drawn (chat, scoreboard, tab list, name tags, menus). Only drawing changes: copied chat, filters and
 * commands still see real names, and nobody else sees the nicknames.
 *
 * Only whole names are replaced: a name counts when the characters around it are not letters, digits or `_`
 * (a `§` color code right before it counts as a boundary), so a nickname for "Cat" never changes "Catch".
 * `&` color codes in nicknames work; the text after a colored nickname keeps the color it had before it.
 *
 * Commands: `/sf nick`. Saved in `config/skyfart/nicknames.json`. Hook: `StringDecomposerMixin`. Written for SkyFart.
 */
object Nicknames {

    private val file = File(SkyFart.configDir, "nicknames.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Your own nickname, or null. */
    var self: String? = null
        private set

    /** Other players' nicknames by username (as typed; matched ignoring case). */
    val players: LinkedHashMap<String, String> = linkedMapOf()

    private val validName = Regex("^[A-Za-z0-9_]{1,16}$")

    /** Usernames to nicknames, lowercase keys, with your own name included. Rebuilt on changes and name changes. */
    @Volatile private var lookup: Map<String, String> = emptyMap()
    @Volatile private var pattern: Regex? = null
    private var builtFor: String? = null

    /** Replaced strings by original. Text is drawn every frame, so this keeps the cost to a map lookup. */
    private val cache = ConcurrentHashMap<String, String>()

    init {
        load()
    }

    fun isValidName(name: String): Boolean = validName.matches(name)

    fun setSelf(nickname: String?) {
        self = nickname?.let(::colorCodes)
        changed()
    }

    fun set(username: String, nickname: String) {
        players.keys.firstOrNull { it.equals(username, ignoreCase = true) }?.let(players::remove)
        players[username] = colorCodes(nickname)
        changed()
    }

    fun remove(username: String): Boolean {
        val key = players.keys.firstOrNull { it.equals(username, ignoreCase = true) } ?: return false
        players.remove(key)
        changed()
        return true
    }

    private fun colorCodes(text: String): String = text.replace(Regex("&([0-9a-fk-orA-FK-OR])"), "§$1")

    private fun changed() {
        builtFor = null
        save()
    }

    private fun rebuild() {
        val own = runCatching { mc.user.name }.getOrNull()
        val map = LinkedHashMap<String, String>()
        for ((name, nick) in players) map[name.lowercase()] = nick
        if (own != null && self != null) map[own.lowercase()] = self!!
        lookup = map
        // Longest names first, so a name that starts another name never wins over it.
        val names = map.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        pattern = if (map.isEmpty()) null else Regex("""(?:(?<=§[0-9a-zA-Z])|(?<![A-Za-z0-9_§]))($names)(?![A-Za-z0-9_])""", RegexOption.IGNORE_CASE)
        cache.clear()
        builtFor = own ?: ""
    }

    /** [text] with every whole username replaced by its nickname. */
    @JvmStatic
    fun replace(text: String): String {
        if (self == null && players.isEmpty()) return text
        if (builtFor == null || (self != null && builtFor != runCatching { mc.user.name }.getOrNull())) rebuild()
        val regex = pattern ?: return text
        if (text.isEmpty()) return text
        cache[text]?.let { return it }
        val result = if (!regex.containsMatchIn(text)) text else regex.replace(text) { match ->
            val nick = lookup[match.value.lowercase()] ?: return@replace match.value
            if ('§' !in nick) nick else nick + restoreCode(text, match.range.first)
        }
        if (cache.size > 4096) cache.clear()
        cache[text] = result
        return result
    }

    /** The color code in effect before [index], to put back after a colored nickname. */
    private fun restoreCode(text: String, index: Int): String {
        var i = index - 2
        while (i >= 0) {
            if (text[i] == '§' && text[i + 1].lowercaseChar() in "0123456789abcdefr") return "§" + text[i + 1]
            i--
        }
        return "§r"
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            self = json.get("self")?.takeIf { it.isJsonPrimitive }?.asString
            json.getAsJsonObject("players")?.entrySet()?.forEach { (name, nick) -> players[name] = nick.asString }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            self?.let { json.addProperty("self", it) }
            json.add("players", JsonObject().apply { players.forEach { (name, nick) -> addProperty(name, nick) } })
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
