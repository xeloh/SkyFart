package com.skyfart.features.impl.misc

import com.skyfart.features.impl.render.Nicknaming
import com.skyfart.utils.PlayerNames.NAME
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import java.util.Optional

/**
 * Streamer Mode, for text that shows more about a player than the name: a rank and SkyBlock level together can give
 * somebody away. Both are swapped for the made-up ones of [StreamerNames.Alias], colors included.
 *
 * This works on whole messages rather than on single strings (as [Nicknames] does), because a level, a rank and a name
 * often arrive as separate pieces. It returns a changed copy at the moment text is laid out; the message itself is
 * never touched, so everything reads as before once Streamer Mode is off.
 *
 * Hooks: `GuiMessageMixin` (chat), `PlayerTabOverlayMixin` (tab list), `EntityRendererMixin` (name tags),
 * `ItemStackMixin` (tooltips). Written for SkyFart.
 */
object StreamerTags {

    /** A made-up Hypixel rank. [parts] are the pieces of `[RANK]` with their colors; [color] is the name's color. */
    enum class Rank(val color: ChatFormatting, vararg val parts: Pair<String, ChatFormatting>) {
        NONE(ChatFormatting.GRAY),
        VIP(ChatFormatting.GREEN, "[VIP]" to ChatFormatting.GREEN),
        VIP_PLUS(ChatFormatting.GREEN, "[VIP" to ChatFormatting.GREEN, "+" to ChatFormatting.GOLD, "]" to ChatFormatting.GREEN),
        MVP(ChatFormatting.AQUA, "[MVP]" to ChatFormatting.AQUA),
        MVP_PLUS(ChatFormatting.AQUA, "[MVP" to ChatFormatting.AQUA, "+" to ChatFormatting.RED, "]" to ChatFormatting.AQUA),
        MVP_PLUS_PLUS(ChatFormatting.GOLD, "[MVP" to ChatFormatting.GOLD, "++" to ChatFormatting.RED, "]" to ChatFormatting.GOLD),
    }

    const val MAX_LEVEL = 450

    /** A name with the level (1: the digits), emblem (2) and rank (3) before it, as far as there are any; 4 is the name. */
    private val tagged = Regex(
        "(?:\\[(?:Lv\\.? ?)?(\\d{1,4})] ([^\\w\\s\\[]{1,3} )?)?(${StreamerNames.RANKS})?(?<!\\w)$NAME\\b"
    )

    /** What follows the name of somebody talking: perhaps a guild tag, then a colon. */
    private val talking = Regex("^(?: \\[[^\\]]*])?: ")

    private val cache = HashMap<Component, Component>()
    private val chatCache = HashMap<Component, Component>()

    /** Names changed ([Nicknames.rebuild]). */
    fun clear() {
        cache.clear()
        chatCache.clear()
    }

    /** [text] as it is drawn in the tab list, a name tag or a tooltip. */
    @JvmStatic
    fun mask(text: Component): Component = mask(text, false)

    /** [text] as it is laid out in chat, where ranks stand before names. */
    @JvmStatic
    fun maskChat(text: Component): Component = mask(text, true)

    @JvmStatic
    fun maskAll(lines: List<Component>): List<Component> {
        if (!Nicknaming.streamerMode) return lines
        val masked = lines.map(::mask)
        return if (masked.indices.all { masked[it] === lines[it] }) lines else masked
    }

    private fun mask(text: Component, chat: Boolean): Component {
        if (!Nicknaming.streamerMode) return text
        val cache = if (chat) chatCache else cache
        cache[text]?.let { return it }
        if (cache.size > 2048) cache.clear()
        return (rewrite(text, chat) ?: text).also { cache[text] = it }
    }

    /** Text taken apart: every character with its own style, § codes applied. */
    private class Styled {
        val text = StringBuilder()
        val styles = ArrayList<Style>()

        fun add(part: String, style: Style) {
            text.append(part)
            repeat(part.length) { styles += style }
        }

        fun add(from: Styled, start: Int, end: Int, restyle: (Style) -> Style = { it }) {
            for (i in start until end) {
                text.append(from.text[i])
                styles += restyle(from.styles[i])
            }
        }

        fun addLegacy(part: String, base: Style) {
            var style = base
            var i = 0
            while (i < part.length) {
                if (part[i] == '§') {
                    if (i + 1 >= part.length) break
                    ChatFormatting.getByCode(part[i + 1])?.let { style = if (it == ChatFormatting.RESET) base else style.applyLegacyFormat(it) }
                    i += 2
                    continue
                }
                text.append(part[i])
                styles += style
                i++
            }
        }

        fun build(): Component {
            val result = Component.empty()
            var start = 0
            while (start < text.length) {
                var end = start + 1
                while (end < text.length && styles[end] == styles[start]) end++
                result.append(Component.literal(text.substring(start, end)).withStyle(styles[start]))
                start = end
            }
            return result
        }
    }

    /** [text] with the players in it masked, or null if it names none. */
    private fun rewrite(text: Component, chat: Boolean): Component? {
        val from = Styled()
        text.visit({ style, part ->
            from.addLegacy(part, style)
            Optional.empty<Unit>()
        }, Style.EMPTY)
        val plain = from.text.toString()

        val to = Styled()
        var done = 0
        for (match in tagged.findAll(plain)) {
            val name = match.groups[4]!!
            val alias = StreamerNames.aliases[name.value.lowercase()] ?: continue
            val level = match.groups[1]
            val emblem = match.groups[2]
            val rank = match.groups[3]
            if (alias.exact != null && alias.exact != name.value) continue
            if (alias.word && level == null && rank == null && !StreamerNames.inNamePlace(plain, name.range.first, name.range.last + 1)) continue

            val end = name.range.last + 1
            val nameStyle = from.styles[name.range.first]
            to.add(from, done, level?.range?.first ?: rank?.range?.first ?: name.range.first)
            if (level != null) {
                val color = levelColor(alias.level)
                to.add(alias.level.toString(), from.styles[level.range.first].withColor(color))
                // An emblem is the player's own choice, so it goes.
                to.add(from, level.range.last + 1, emblem?.range?.first ?: rank?.range?.first ?: name.range.first)
            }

            val before = plain.substring(0, match.range.first)
            val speaks = chat && (level != null || CHANNELS.any(before::endsWith)) && talking.containsMatchIn(plain.substring(end))
            if (rank != null || speaks) {
                for ((part, color) in alias.rank.parts) to.add(part, nameStyle.withColor(color))
                if (alias.rank != Rank.NONE) to.add(" ", nameStyle)
            }
            // The color of a name is that of the rank, also where the rank itself is not written out.
            val recolor = level != null || rank != null || nameStyle.color in rankColors
            val style = if (recolor) nameStyle.withColor(alias.rank.color) else nameStyle
            // A nickname of your own is put in later, when the text is drawn.
            to.add(if (Nicknames.isMasked(name.value)) alias.text else name.value, style)
            done = end

            // Public chat is gray for players without a rank and white for the others.
            if (speaks && level != null && before.isEmpty()) {
                val (old, new) = if (alias.rank == Rank.NONE) white to ChatFormatting.GRAY else gray to ChatFormatting.WHITE
                to.add(from, end, plain.length) { if (it.color == old) it.withColor(new) else it }
                done = plain.length
                break
            }
        }
        if (done == 0) return null
        to.add(from, done, plain.length)
        return to.build()
    }

    private val CHANNELS = listOf("Party > ", "Guild > ", "Officer > ", "Co-op > ", "From ", "To ")

    private val gray = TextColor.fromLegacyFormat(ChatFormatting.GRAY)
    private val white = TextColor.fromLegacyFormat(ChatFormatting.WHITE)
    private val rankColors = Rank.entries.map { TextColor.fromLegacyFormat(it.color) }.toSet()

    /** The color SkyBlock gives a level: a new one every 40 levels. */
    private fun levelColor(level: Int): ChatFormatting = LEVEL_COLORS[(level / 40).coerceAtMost(LEVEL_COLORS.lastIndex)]

    private val LEVEL_COLORS = listOf(
        ChatFormatting.GRAY, ChatFormatting.WHITE, ChatFormatting.YELLOW, ChatFormatting.GREEN, ChatFormatting.DARK_GREEN, ChatFormatting.AQUA,
        ChatFormatting.DARK_AQUA, ChatFormatting.BLUE, ChatFormatting.LIGHT_PURPLE, ChatFormatting.DARK_PURPLE, ChatFormatting.GOLD, ChatFormatting.RED, ChatFormatting.DARK_RED,
    )
}
