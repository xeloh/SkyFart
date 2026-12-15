package com.skyfart.features.impl.customize

/**
 * Tab completion for a text box: the options that start with what was typed come first, then those that contain it.
 * Pressing Tab again goes to the next match, Shift + Tab to the previous one. The `minecraft:` of item ids is optional.
 */
class Completer(private val options: (typed: String) -> List<String>) {

    /** What the player typed before the first Tab, and the match shown since. */
    private var typed = ""
    private var shown: String? = null
    private var index = 0

    /** The text to put into the box, or null when nothing matches. */
    fun next(text: String, backwards: Boolean): String? {
        val cycling = text == shown
        if (!cycling) typed = text
        val matches = matches(typed).ifEmpty { return null }
        index = when {
            cycling -> Math.floorMod(index + if (backwards) -1 else 1, matches.size)
            backwards -> matches.lastIndex
            else -> 0
        }
        return matches[index].also { shown = it }
    }

    /** The rest of the first option that starts with [text], drawn in grey behind it. */
    fun rest(text: String): String? {
        val query = key(text).ifEmpty { return null }
        val match = options(text).firstOrNull { key(it).startsWith(query) } ?: return null
        return match.removePrefix("minecraft:").drop(query.length).ifEmpty { null }
    }

    private fun matches(text: String): List<String> {
        val query = key(text)
        val (first, others) = options(text).partition { key(it).startsWith(query) }
        return first + others.filter { query in key(it) }
    }

    private fun key(text: String) = text.trim().lowercase().removePrefix("minecraft:")
}
