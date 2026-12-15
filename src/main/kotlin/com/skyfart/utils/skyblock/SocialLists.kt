package com.skyfart.utils.skyblock

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.skyfart.SkyFart
import com.skyfart.utils.PlayerNames.NAME
import com.skyfart.utils.PlayerNames.RANK
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.ChatFormatting
import java.io.File

/**
 * Your Hypixel friends and guild members, as far as chat has shown them: the pages of `/fl`, the members of
 * `/g list`, and the join/leave messages of both. Nothing is sent or asked for; a list is complete once you have run
 * `/g list` and opened every `/fl` page. Saved in `config/skyfart/social_lists.json`. Written for SkyFart.
 */
object SocialLists {
    private val file = File(SkyFart.configDir, "social_lists.json")
    private val gson = Gson()

    /** Lowercase names. Replaced as a whole on change. */
    @Volatile var friends: Set<String> = emptySet()
        private set
    @Volatile var guild: Set<String> = emptySet()
        private set

    private enum class Reading { NOTHING, FRIENDS, GUILD }

    private var reading = Reading.NOTHING
    private var readingSince = 0L
    private val guildPage = LinkedHashSet<String>()

    private val friendsHeader = Regex("Friends \\(Page \\d+ of \\d+\\)")
    private val friendLine = Regex("^$RANK$NAME is (?:currently offline|in |offline|online).*$")
    private val friendSeen = Regex("^Friend > $RANK$NAME (?:joined|left)\\.$")
    private val friendAdded = Regex("^You are now friends with $RANK$NAME$")
    private val friendRemoved = Regex("^(?:You removed $RANK$NAME from your friends list!|$RANK$NAME removed you from their friends list!)$")
    private val guildSeen = Regex("^Guild > $RANK$NAME (?:joined|left)\\.$")
    private val guildJoined = Regex("^$RANK$NAME joined the guild!$")
    private val guildLeft = Regex("^$RANK$NAME (?:left the guild!|was kicked from the guild by .*)$")
    private val guildName = Regex("^$RANK$NAME$")

    fun init() {
        load()
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay) ChatFormatting.stripFormatting(message.string)?.lines()?.forEach { onLine(it.trim()) }
        }
    }

    private fun onLine(line: String) {
        if (line.isEmpty()) return
        if (friendsHeader.containsMatchIn(line)) return read(Reading.FRIENDS)
        if (line.startsWith("Guild Name: ")) {
            guildPage.clear()
            return read(Reading.GUILD)
        }
        if (reading != Reading.NOTHING && System.currentTimeMillis() - readingSince > 2000) reading = Reading.NOTHING
        when (reading) {
            Reading.FRIENDS -> {
                val name = friendLine.find(line)?.groupValues?.get(1)
                if (name != null) return addFriend(name)
                if (line.startsWith("---")) reading = Reading.NOTHING
            }
            Reading.GUILD -> {
                if (line.startsWith("Total Members:")) {
                    reading = Reading.NOTHING
                    if (guildPage.isNotEmpty()) update(guild = guildPage.toSet())
                    return
                }
                // `[MVP+] Name ●  [VIP] Other ●`, between `-- Rank --` headings.
                if ('●' in line) line.split('●').forEach { part -> guildName.find(part.trim())?.let { guildPage += it.groupValues[1].lowercase() } }
                return
            }
            Reading.NOTHING -> Unit
        }
        friendSeen.find(line)?.let { return addFriend(it.groupValues[1]) }
        friendAdded.find(line)?.let { return addFriend(it.groupValues[1]) }
        friendRemoved.find(line)?.let { match -> return update(friends = friends - match.groupValues.drop(1).map { it.lowercase() }.toSet()) }
        (guildSeen.find(line) ?: guildJoined.find(line))?.let { return update(guild = guild + it.groupValues[1].lowercase()) }
        guildLeft.find(line)?.let { return update(guild = guild - it.groupValues[1].lowercase()) }
        if (line == "You left the guild!") update(guild = emptySet())
    }

    private fun read(what: Reading) {
        reading = what
        readingSince = System.currentTimeMillis()
    }

    private fun addFriend(name: String) = update(friends = friends + name.lowercase())

    private fun update(friends: Set<String> = this.friends, guild: Set<String> = this.guild) {
        if (friends == this.friends && guild == this.guild) return
        this.friends = friends
        this.guild = guild
        dirty = true
    }

    private var dirty = false

    /** Saves the lists if they changed. Called now and then rather than for every line of a list. */
    fun saveIfChanged() {
        if (!dirty) return
        dirty = false
        val json = JsonObject()
        json.add("friends", JsonArray().apply { friends.forEach(::add) })
        json.add("guild", JsonArray().apply { guild.forEach(::add) })
        runCatching {
            file.parentFile.mkdirs()
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            friends = json.getAsJsonArray("friends")?.map { it.asString }?.toSet() ?: emptySet()
            guild = json.getAsJsonArray("guild")?.map { it.asString }?.toSet() ?: emptySet()
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }
}
