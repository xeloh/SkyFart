package com.skyfart.features.impl.misc

import com.skyfart.features.impl.render.Nicknaming
import net.minecraft.world.entity.player.PlayerSkin

/**
 * Streamer Mode inside the Profile Viewer: its screens ask here what to show for a player. Everything is as it really
 * is while Streamer Mode is off. Lookups always use the real username; a made-up name typed (or picked) in the viewer's
 * search is turned back into the real one by [realName]. Call on the render thread. Written for SkyFart.
 */
object StreamerProfiles {

    val active: Boolean get() = Nicknaming.streamerMode

    /** The alias of [name], who may be a player nobody has met so far, as anyone can be looked up. */
    private fun aliasOf(name: String): StreamerNames.Alias {
        StreamerNames.aliases[name.lowercase()]?.let { return it }
        return StreamerNames.aliasOf(name).also { Nicknames.rebuild() }
    }

    /** Gives [names] their aliases, so that they are never drawn as they are. */
    fun learn(names: Collection<String>) {
        if (!active) return
        val new = names.filter { it.lowercase() !in StreamerNames.aliases }.ifEmpty { return }
        new.forEach(StreamerNames::aliasOf)
        Nicknames.rebuild()
    }

    fun learn(name: String) = learn(listOf(name))

    /** The name to show. Your own nickname is put in when the text is drawn, so your name is left for that. */
    fun name(name: String): String {
        if (!active) return name
        val alias = aliasOf(name)
        return if (Nicknames.isMasked(name)) alias.text else name
    }

    /** Like [name], for a text box: that may cut a name off, and part of a name is not recognized when drawn. */
    fun typedName(name: String): String = if (active) aliasOf(name).text else name

    /** The username behind a Streamer Mode name, or [input] if it is none. */
    fun realName(input: String): String {
        if (!active || '#' !in input) return input
        return StreamerNames.aliases.entries.firstOrNull { it.value.text.equals(input.trim(), ignoreCase = true) }?.key ?: input
    }

    /** The SkyBlock XP to show: 100 per level, at the made-up level chat and the tab list show as well. */
    fun experience(name: String, real: Int): Int {
        if (!active) return real
        val level = aliasOf(name).level
        return level * 100 + level * 37 % 100
    }

    /** Steve or Alex. Unlike in the world this goes for your own skin too, as the viewer shows it next to your stats. */
    fun skin(name: String, real: PlayerSkin): PlayerSkin = if (active) StreamerSkins.default(aliasOf(name)) else real
}
