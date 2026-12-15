package com.skyfart.features.impl.render

import com.google.gson.JsonPrimitive
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.LinkedTextSetting
import com.skyfart.clickgui.settings.impl.NameListSetting
import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.misc.Nicknames
import com.skyfart.features.impl.misc.SharedNicks
import com.skyfart.features.impl.misc.StreamerNames
import com.skyfart.utils.Color
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.SocialLists
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player

/**
 * Switch and settings of the nicknames ([Nicknames]), name tag hiding, name colors, and the opt-in nicknames other
 * SkyFart users published ([SharedNicks]) with its filters. Written for SkyFart.
 */
object Nicknaming : Module(
    name = "Nickname",
    category = Category.MISC,
    description = "Nicknames and name colors for you and other players, Streamer Mode, and name tag hiding. Other players are nicknamed with /sf nick.",
    toggled = true,
) {
    override val legacyNames: List<String> get() = listOf("Nicknaming")
    override val legacySettings: Map<String, String> get() = mapOf("Recolor My Name" to "Recolor", "See Other SkyFart Users' Nicks" to "Shared Nicks")

    private val streamer by BooleanSetting("Streamer Mode", false, desc = "Shows every player as SkyblockPlayer#0001, #0002, ... with a random rank and SkyBlock level, and other players as Steve or Alex. These stay the same until you close the game. Your own skin stays, and your nickname if you set one. Chat shows the real names again when you turn it off.")

    /** Whether names are hidden right now. */
    val streamerMode: Boolean get() = enabled && streamer

    init {
        +SectionSetting("Nicknames")
        +LinkedTextSetting(
            "My Nickname", "Shown instead of your name, only to you. & color codes work. Empty: your real name.", "e.g. &bFrosty", Nicknames.MAX_LENGTH,
            get = { Nicknames.self.orEmpty().replace('§', '&') }, set = { Nicknames.setSelf(it) },
        )
        +SectionSetting("Name Tags")
    }

    private val hideOwn by BooleanSetting("Hide Own Nametag", false, desc = "Hides the name tag above your own head. Minecraft does not draw it by itself; this covers mods that do.")
    private val hideAll by BooleanSetting("Hide All Nametags", false, desc = "Hides the name tags above all players, including NPCs that are player models.")

    init {
        +SectionSetting("Name Recoloring")
    }

    val recolorSelf by BooleanSetting("Recolor", false, desc = "Draws your nickname (or your name if you have none) in the style below.")
    val gradient by BooleanSetting("Gradient", false, desc = "Fades from Name Color to Gradient End.").withDependency { recolorSelf }
    val nameColor by ColorSetting("Name Color", Color(85, 255, 255), desc = "Color of the name, or where the gradient starts.").withDependency { recolorSelf }
    val nameColorEnd by ColorSetting("Gradient End", Color(255, 85, 255), desc = "Where the gradient ends.").withDependency { recolorSelf && gradient }
    val bold by BooleanSetting("Bold", false, desc = "Draws the name in bold.").withDependency { recolorSelf }
    val italic by BooleanSetting("Italic", false, desc = "Draws the name in italics.").withDependency { recolorSelf }
    val underline by BooleanSetting("Underline", false, desc = "Underlines the name.").withDependency { recolorSelf }

    init {
        +SectionSetting("Other SkyFart Users")
    }

    private val seeOthers by BooleanSetting("Shared Nicks", false, desc = "Downloads the public list of nicknames SkyFart users published and shows them. Nothing about you is sent. Nicknames you set yourself come first.")
    private val friendsOnly by BooleanSetting("Friends Only", false, desc = "Shows published nicknames of your friends. Open your /fl pages once so SkyFart knows them. Several filters add up.").withDependency { seeOthers }
    private val guildOnly by BooleanSetting("Guild Only", false, desc = "Shows published nicknames of your guild. Run /g list once so SkyFart knows its members. Several filters add up.").withDependency { seeOthers }
    private val whitelistOnly by BooleanSetting("Whitelist Only", false, desc = "Shows published nicknames of the players below. Several filters add up.").withDependency { seeOthers }
    private val whitelist = +NameListSetting("Nick Whitelist", "Players whose published nickname you want to see.").withDependency { seeOthers && whitelistOnly }
    private val url by StringSetting("List Address", SharedNicks.DEFAULT_URL, 200, desc = "Where the public list is downloaded from (https only).", placeholder = SharedNicks.DEFAULT_URL).withDependency { seeOthers }

    init {
        +ActionSetting("Copy My Entry", "Copies your name and nickname in the format of the public list, to send in as a pull request or issue on GitHub.") {
            val nick = Nicknames.self ?: return@ActionSetting modMessage("§7Set a nickname first.")
            mc.keyboardHandler.clipboard = "${JsonPrimitive(mc.user.name)}: ${JsonPrimitive(nick.replace('§', '&'))}"
            modMessage("Copied your entry. Send it in on github.com/xeloh/SkyFart to publish it.")
        }.withDependency { seeOthers }

        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        // Before the message is shown, so a new player's name is never drawn.
        ClientReceiveMessageEvents.ALLOW_GAME.register { message, overlay ->
            if (!overlay && streamerMode && StreamerNames.readChat(message.string)) Nicknames.rebuild()
            true
        }
    }

    /** Everything that decides how names are drawn. */
    private data class Key(
        val enabled: Boolean, val name: String, val self: Boolean, val gradient: Boolean, val color: Int, val end: Int,
        val streamer: Boolean, val format: List<Boolean>, val shared: Map<String, String>?, val filters: List<Any>,
    )

    private var applied: Key? = null
    private var ticks = 0

    private fun tick() {
        val newPlayers = streamerMode && StreamerNames.scan()
        if (newPlayers) Nicknames.rebuild()
        if (++ticks % 5 != 0) return
        // New players come in bursts (a lobby's tab list), so not at once for each.
        if (ticks % 20 == 0) Nicknames.refreshChat()
        if (enabled && seeOthers) SharedNicks.refresh(url)
        if (ticks % 200 == 0) SocialLists.saveIfChanged()
        val key = Key(
            enabled, mc.user.name, recolorSelf, gradient, nameColor.rgba, nameColorEnd.rgba, streamerMode, listOf(bold, italic, underline),
            if (seeOthers) SharedNicks.nicks else null,
            if (!seeOthers) emptyList() else listOf(friendsOnly, guildOnly, whitelistOnly, whitelist.value, SocialLists.friends, SocialLists.guild),
        )
        // The maps and sets are the same objects while nothing changed, which makes this comparison cheap.
        if (key == applied) return
        applied = key
        Nicknames.rebuild()
        Nicknames.refreshChat()
    }

    /** The published nicknames to show, after the filters. */
    fun sharedNicks(): Map<String, String> {
        if (!seeOthers) return emptyMap()
        val all = SharedNicks.nicks
        if (!friendsOnly && !guildOnly && !whitelistOnly) return all
        return all.filterKeys { name ->
            val lower = name.lowercase()
            (friendsOnly && lower in SocialLists.friends) || (guildOnly && lower in SocialLists.guild) || (whitelistOnly && name in whitelist)
        }
    }

    /** `EntityRendererMixin`, by way of [EntityHider]. */
    fun hideName(entity: Entity): Boolean = enabled && entity is Player && (hideAll || (hideOwn && entity === mc.player))
}
