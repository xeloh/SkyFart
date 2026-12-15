package com.skyfart.features.impl.misc

import com.skyfart.SkyFart.mc
import com.skyfart.features.impl.render.Nicknaming
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.core.ClientAsset
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.player.PlayerModelType
import net.minecraft.world.entity.player.PlayerSkin
import java.util.WeakHashMap

/**
 * Streamer Mode: other players look like Steve or Alex, without capes, in the world and in the tab list. Your own skin
 * stays, and so do the skins of NPCs and the icons of SkyBlock's tab list. Hook: `PlayerInfoMixin`, where both the
 * world and the tab list get a player's skin from. Written for SkyFart.
 */
object StreamerSkins {
    private val steve = skin("entity/player/wide/steve", PlayerModelType.WIDE)
    private val alex = skin("entity/player/slim/alex", PlayerModelType.SLIM)

    private fun skin(path: String, model: PlayerModelType) =
        PlayerSkin(ClientAsset.ResourceTexture(Identifier.withDefaultNamespace(path)), null, null, model, true)

    /** The tab list text a player was last looked up for, and who it is. */
    private class Entry(val line: Component?, val player: String?)

    private val entries = WeakHashMap<PlayerInfo, Entry>()

    @JvmStatic
    fun of(info: PlayerInfo, real: PlayerSkin): PlayerSkin {
        if (!Nicknaming.streamerMode) return real
        val player = playerOf(info) ?: return real
        if (player.equals(mc.user.name, ignoreCase = true)) return real
        return if (StreamerNames.aliases[player.lowercase()]?.slim == true) alex else steve
    }

    fun default(alias: StreamerNames.Alias): PlayerSkin = if (alias.slim) alex else steve

    /** The player [info] stands for: themselves, or the one named in a line of SkyBlock's tab list. Null: nobody. */
    private fun playerOf(info: PlayerInfo): String? {
        if (info.profile.id.version() == 4) return info.profile.name
        val line = info.tabListDisplayName
        entries[info]?.let { if (it.line === line) return it.player }
        return line?.string?.let(StreamerNames::leveledIn).also { entries[info] = Entry(line, it) }
    }
}
