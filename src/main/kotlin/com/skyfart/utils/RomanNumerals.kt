package com.skyfart.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import java.util.Optional

/**
 * Converts Roman numerals such as `Sharpness VI` to `Sharpness 6`. SkyFart's own implementation.
 *
 * Hypixel builds lore lines from several sibling components and also embeds legacy `§` formatting codes in their
 * text, so a line is matched as a whole: the text of every sibling is joined, `§` codes are skipped while matching,
 * and each replacement is mapped back onto the sibling (and style) it came from. A numeral split across siblings or
 * interrupted by a formatting code is still found, and the formatting stays as it was.
 */
object RomanNumerals {
    /** Largest value that is converted. */
    const val MAX = 20

    /** A run of numeral letters standing on its own (matched on the text without `§` codes). */
    private val TOKEN = Regex("""(?<![\p{L}\p{N}'’])[IVX]+(?![\p{L}\p{N}'’])""")

    /** Lowercase word after a lone "I", meaning it is the pronoun ("I can"), not a number. */
    private val PRONOUN_FOLLOWER = Regex("""\s+\p{Ll}""")

    private fun valueOf(c: Char): Int = when (c) {
        'I' -> 1
        'V' -> 5
        'X' -> 10
        else -> 0
    }

    /** The value of a canonical numeral between 1 and [MAX], otherwise null (`IIII`, `VX` and `XXI` are rejected). */
    fun parse(numeral: String): Int? {
        if (numeral.isEmpty() || numeral.length > 5) return null
        var total = 0
        for (i in numeral.indices) {
            val value = valueOf(numeral[i])
            if (value == 0) return null
            val next = if (i + 1 < numeral.length) valueOf(numeral[i + 1]) else 0
            total += if (value < next) -value else value
        }
        return total.takeIf { it in 1..MAX && toRoman(it) == numeral }
    }

    /** The canonical numeral for 1..[MAX]. */
    fun toRoman(number: Int): String {
        require(number in 1..MAX)
        val tens = "X".repeat(number / 10)
        val ones = when (val rest = number % 10) {
            9 -> "IX"
            4 -> "IV"
            else -> (if (rest >= 5) "V" else "") + "I".repeat(rest % 5)
        }
        return tens + ones
    }

    /** Replaces every standalone numeral from I to XX in [text] with its number; `§` codes are kept. */
    fun replace(text: String): String {
        val edits = edits(text) ?: return text
        val result = StringBuilder(text.length)
        for (i in text.indices) result.append(edits[i] ?: text[i].toString())
        return result.toString()
    }

    /**
     * [replace] on a whole component tree (its literal text and all siblings), keeping every piece's style:
     * colours, hover and click events.
     */
    fun replace(component: Component): Component {
        val pieces = ArrayList<Pair<Style, String>>()
        component.visit(FormattedText.StyledContentConsumer<Unit> { style: Style, text: String ->
            if (text.isNotEmpty()) pieces += style to text
            Optional.empty()
        }, Style.EMPTY)
        val raw = pieces.joinToString("") { it.second }
        val edits = edits(raw) ?: return component

        val result = Component.empty()
        var offset = 0
        for ((style, text) in pieces) {
            val piece = StringBuilder(text.length)
            for (i in text.indices) piece.append(edits[offset + i] ?: text[i].toString())
            offset += text.length
            if (piece.isNotEmpty()) result.append(Component.literal(piece.toString()).withStyle(style))
        }
        return result
    }

    /**
     * The changes to make in [raw]: character index to its replacement (the number on a numeral's first letter, ""
     * on its other letters), or null if there is nothing to replace.
     */
    private fun edits(raw: String): Map<Int, String>? {
        if (raw.none { it == 'I' || it == 'V' || it == 'X' }) return null
        // The visible text, without `§x` codes, and where each of its characters is in raw.
        val visible = StringBuilder(raw.length)
        val toRaw = IntArray(raw.length)
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '§' && i + 1 < raw.length) {
                i += 2
                continue
            }
            toRaw[visible.length] = i
            visible.append(raw[i])
            i++
        }
        val text = visible.toString()
        var edits: HashMap<Int, String>? = null
        for (match in TOKEN.findAll(text)) {
            val number = parse(match.value) ?: continue
            if (match.value == "I" && PRONOUN_FOLLOWER.matchesAt(text, match.range.last + 1)) continue
            val map = edits ?: HashMap<Int, String>().also { edits = it }
            for (index in match.range) map[toRaw[index]] = if (index == match.range.first) number.toString() else ""
        }
        return edits
    }
}
