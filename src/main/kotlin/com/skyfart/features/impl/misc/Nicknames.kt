package com.skyfart.features.impl.misc

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.features.impl.render.Nicknaming
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.utils.PlayerNames
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSink
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Client-side nicknames: your own name and other players' names are shown as a nickname of your choice wherever
 * text is drawn (chat, scoreboard, tab list, name tags, menus). Only drawing changes: copied chat, filters and
 * commands still see real names.
 *
 * Only whole names are replaced: a name counts when the characters around it are not letters, digits or `_`
 * (a `§` color code right before it counts as a boundary), so a nickname for "Cat" never changes "Catch".
 * `&` color codes in nicknames work; the text after a nickname keeps the style it had before it.
 *
 * With Streamer Mode on, every player's name is drawn as a number instead ([StreamerNames]), with a made-up rank and
 * level ([StreamerTags]) and a default skin ([StreamerSkins]).
 *
 * Switched on, recolored and filtered by [Nicknaming]. Commands: `/sf nick`. Saved in
 * `config/skyfart/nicknames.json`. Hook: `StringDecomposerMixin`. Written for SkyFart.
 */
object Nicknames {

    private val file = File(SkyFart.configDir, "nicknames.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    const val MAX_LENGTH = 48

    /** Your own nickname, or null. */
    var self: String? = null
        private set

    /** Other players' nicknames by username (as typed; matched ignoring case). */
    val players: LinkedHashMap<String, String> = linkedMapOf()

    /** How names are drawn right now: lowercase username to its look. Replaced as a whole. */
    @Volatile private var looks: Map<String, Look> = emptyMap()

    /** Drawn strings by original, [UNCHANGED] for those without a nickname. Text is drawn every frame, so this keeps the cost to a map lookup. */
    private val cache = ConcurrentHashMap<String, Any>()
    private val UNCHANGED = Any()

    init {
        load()
    }

    fun isValidName(name: String): Boolean = PlayerNames.isValid(name)

    fun setSelf(nickname: String?) {
        self = nickname?.let(::colorCodes)?.ifBlank { null }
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

    fun colorCodes(text: String): String = text.replace(Regex("&([0-9a-fk-orA-FK-OR])"), "§$1")

    private fun changed() {
        rebuild()
        save()
    }

    /** Rebuilds how every name is drawn. Called by [Nicknaming] when a setting, list or your name changes. */
    fun rebuild() {
        val map = HashMap<String, Look>()
        if (Nicknaming.enabled) {
            for ((name, nick) in Nicknaming.sharedNicks()) map[name.lowercase()] = look(nick, recolor = false)
            for ((name, nick) in players) map[name.lowercase()] = look(nick, recolor = false)
            val own = mc.user.name
            map.remove(own.lowercase())
            var nick = self
            var name = own
            if (Nicknaming.streamerMode) {
                map.clear()
                val alias = StreamerNames.aliasOf(own)
                for ((player, other) in StreamerNames.aliases) map[player] = look(other)
                // Your own nickname stays, unless your real name is in it.
                nick = nick?.takeUnless { (ChatFormatting.stripFormatting(it) ?: it).contains(own, ignoreCase = true) }
                name = alias.text
            }
            if (nick != null || Nicknaming.recolorSelf) map[own.lowercase()] = look(nick ?: name, Nicknaming.recolorSelf)
        }
        looks = map
        cache.clear()
        StreamerTags.clear()
        chatOutdated = true
    }

    /** Whether [name] is drawn as its Streamer Mode alias. Your own is not while you have a nickname or color. */
    fun isMasked(name: String): Boolean = looks[name.lowercase()]?.alias != null

    /** Set when names changed: chat keeps its lines as they were laid out, with the names of that moment. */
    private var chatOutdated = false

    /** Lays the chat out again from the messages themselves, which always hold the real names. Keeps the scroll position. */
    fun refreshChat() {
        if (!chatOutdated) return
        chatOutdated = false
        val chat = mc.gui.hud.chat
        val scroll = (chat as ChatComponentAccessor).skyfartChatScrollbarPos
        chat.rescaleChat()
        if (scroll > 0) chat.scrollChat(scroll)
    }

    // --- drawing

    /**
     * A nickname ready to draw.
     * @property colors an RGB color per character, or null to use the § codes inside [text]
     * @property alias the Streamer Mode name this is, which has rules of its own for where it counts
     */
    private class Look(val text: String, val colors: IntArray?, val bold: Boolean, val italic: Boolean, val underlined: Boolean, val alias: StreamerNames.Alias? = null)

    private fun look(alias: StreamerNames.Alias): Look = Look(alias.text, null, bold = false, italic = false, underlined = false, alias)

    private fun look(nick: String, recolor: Boolean): Look {
        if (!recolor) return Look(nick, null, bold = false, italic = false, underlined = false)
        val plain = ChatFormatting.stripFormatting(nick) ?: nick
        val start = Nicknaming.nameColor
        val end = if (Nicknaming.gradient) Nicknaming.nameColorEnd else start
        val colors = IntArray(plain.length) { index ->
            val t = if (plain.length < 2) 0f else index / (plain.length - 1f)
            fun mix(a: Int, b: Int) = (a + (b - a) * t).toInt()
            (mix(start.red, end.red) shl 16) or (mix(start.green, end.green) shl 8) or mix(start.blue, end.blue)
        }
        return Look(plain, colors, Nicknaming.bold, Nicknaming.italic, Nicknaming.underline)
    }

    /** A name inside a string, at [start] until [end]. */
    private class Match(val start: Int, val end: Int, val look: Look)

    /** A string with nicknames in it. Draws the nicknames but reports positions in the original [text], as line wrapping needs. */
    class Nicked internal constructor(private val text: String, matches: List<Any>) {
        @Suppress("UNCHECKED_CAST")
        private val matches = matches as List<Match>

        /** Like vanilla's `StringDecomposer.iterateFormatted`, from [offset] on. */
        fun emit(offset: Int, current: Style, reset: Style, output: FormattedCharSink): Boolean {
            var style = current
            var i = offset
            var next = 0
            while (i < text.length) {
                while (next < matches.size && matches[next].start < i) next++
                val match = matches.getOrNull(next)
                if (match != null && match.start == i) {
                    if (!emit(match, style, output)) return false
                    i = match.end
                    continue
                }
                val ch = text[i]
                if (ch == '§') {
                    if (i + 1 >= text.length) break
                    ChatFormatting.getByCode(text[i + 1])?.let { style = if (it == ChatFormatting.RESET) reset else style.applyLegacyFormat(it) }
                    i += 2
                    continue
                }
                val codePoint = codePoint(text, i)
                if (!output.accept(i, style, codePoint)) return false
                i += if (codePoint > 0xFFFF) 2 else 1
            }
            return true
        }

        private fun emit(match: Match, around: Style, output: FormattedCharSink): Boolean {
            val look = match.look
            var style = around
            if (look.bold) style = style.withBold(true)
            if (look.italic) style = style.withItalic(true)
            if (look.underlined) style = style.withUnderlined(true)
            var i = 0
            var drawn = 0
            while (i < look.text.length) {
                val ch = look.text[i]
                if (ch == '§' && look.colors == null) {
                    if (i + 1 >= look.text.length) break
                    ChatFormatting.getByCode(look.text[i + 1])?.let { style = if (it == ChatFormatting.RESET) around else style.applyLegacyFormat(it) }
                    i += 2
                    continue
                }
                val codePoint = codePoint(look.text, i)
                // A nickname counts as standing at the name's start, so a line breaks before it and not inside. Only
                // at the very start of a string it moves along the name, since a break there would never advance.
                val position = if (match.start > 0) match.start else minOf(drawn, match.end - 1)
                val colored = look.colors?.let { style.withColor(it[i]) } ?: style
                if (!output.accept(position, colored, codePoint)) return false
                drawn++
                i += if (codePoint > 0xFFFF) 2 else 1
            }
            return true
        }

        /** The character at [index], joining surrogate pairs; a lone half becomes the replacement character, as in vanilla. */
        private fun codePoint(text: String, index: Int): Int {
            val codePoint = text.codePointAt(index)
            return if (codePoint in 0xD800..0xDFFF) 0xFFFD else codePoint
        }
    }

    /** [text] with its nicknames, or null if it holds none. */
    @JvmStatic
    fun find(text: String): Nicked? {
        val looks = looks
        if (looks.isEmpty() || text.isEmpty()) return null
        val cached = cache[text]
        if (cached != null) return cached as? Nicked

        var matches: ArrayList<Any>? = null
        var i = 0
        while (i < text.length) {
            if (text[i] == '§') {
                i += 2
                continue
            }
            if (!isNameChar(text[i])) {
                i++
                continue
            }
            val start = i
            while (i < text.length && isNameChar(text[i])) i++
            if (i - start > 16) continue
            val name = text.substring(start, i)
            val look = looks[name.lowercase()] ?: continue
            val alias = look.alias
            if (alias != null) {
                if (alias.exact != null && alias.exact != name) continue
                if (alias.word && !StreamerNames.inNamePlace(text, start, i)) continue
            }
            matches = (matches ?: ArrayList()).apply { add(Match(start, i, look)) }
        }
        val result = matches?.let { Nicked(text, it) }
        if (cache.size > 4096) cache.clear()
        cache[text] = result ?: UNCHANGED
        return result
    }

    private fun isNameChar(ch: Char): Boolean = ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_'

    // --- storage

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
