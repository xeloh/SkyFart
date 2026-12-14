package com.skyfart.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import java.util.Optional

/**
 * Converts Roman numerals such as `Sharpness VI` to `Sharpness 6`. SkyFart's own implementation.
 */
object RomanNumerals {
    /** Largest value that is converted. */
    const val MAX = 20

    /**
     * A run of numeral letters standing on its own: at the start, after a non-letter or right after a `§` colour code,
     * and followed by a non-letter.
     */
    private val TOKEN = Regex("""(?:(?<=§[0-9a-fk-or])|(?<![\p{L}\p{N}'’§]))[IVX]+(?![\p{L}\p{N}'’])""")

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

    /** Replaces every standalone numeral from I to XX in [text] with its number. */
    fun replace(text: String): String {
        if (text.none { it == 'I' || it == 'V' || it == 'X' }) return text
        return TOKEN.replace(text) { match ->
            val number = parse(match.value) ?: return@replace match.value
            if (match.value == "I" && PRONOUN_FOLLOWER.matchesAt(text, match.range.last + 1)) return@replace match.value
            number.toString()
        }
    }

    /** [replace] on every piece of [component], keeping styles (colours, hover and click events). */
    fun replace(component: Component): Component {
        val plain = component.string
        if (plain.none { it == 'I' || it == 'V' || it == 'X' }) return component
        var changed = false
        val result = Component.empty()
        component.visit(FormattedText.StyledContentConsumer<Unit> { style: Style, text: String ->
            val replaced = replace(text)
            if (replaced != text) changed = true
            result.append(Component.literal(replaced).withStyle(style))
            Optional.empty()
        }, Style.EMPTY)
        return if (changed) result else component
    }
}
