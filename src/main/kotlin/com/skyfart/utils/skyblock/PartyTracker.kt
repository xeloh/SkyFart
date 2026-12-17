package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.utils.PlayerNames.NAME
import com.skyfart.utils.PlayerNames.RANK
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents

/**
 * Who is in your party and who leads it, followed through Hypixel's party messages.
 *
 * Ported from Odin's PartyUtils (BSD-3-Clause, Copyright (c) 2025, odtheking): which messages to follow and their
 * formats. Changed: every name of a `/party list` line is read, promotions are followed, and a leader who is not
 * known stays unknown (for example when you were already in a party before starting the game).
 */
object PartyTracker {
    private val joinedSelf = Regex("^You have joined $RANK$NAME'?s? party!$")
    private val joined = Regex("^$RANK$NAME joined the party\\.$")
    private val finderJoined = Regex("^Party Finder > $RANK$NAME joined the (?:dungeon )?group! .*$")
    private val finderQueued = Regex("^Party Finder > Your (?:party|group) has been queued in the .*finder!$")
    private val left = listOf(
        Regex("^$RANK$NAME has left the party\\.$"),
        Regex("^$RANK$NAME has been removed from the party\\.$"),
        Regex("^Kicked $RANK$NAME because they were offline\\.$"),
        Regex("^$RANK$NAME was removed from your party because they disconnected\\.$"),
    )
    private val transferLeave = Regex("^The party was transferred to $RANK$NAME because $RANK$NAME left$")
    private val transferBy = Regex("^The party was transferred to $RANK$NAME by $RANK$NAME$")
    private val promoted = Regex("^$RANK$NAME has promoted $RANK$NAME to Party Leader\\.?$")
    private val invited = Regex("^$RANK$NAME invited $RANK$NAME to the party! They have 60 seconds to accept\\.$")
    private val leaderState = Regex("^The party leader,? $RANK$NAME has (?:disconnected, .*|rejoined\\.)$")
    private val listLine = Regex("^Party (Leader|Moderators|Members): (.+)$")
    private val member = Regex("^$RANK$NAME$")
    private val partyWith = Regex("^You'll be partying with: (.+)$")
    private val ended = listOf(
        Regex("^$RANK$NAME has disbanded the party!$"),
        Regex("^You have been kicked from the party by .*$"),
        Regex("^The party was disbanded because .*$"),
        Regex("^You left the party\\.$"),
        Regex("^You are not (?:currently )?in a party.*$"),
    )

    private val members = LinkedHashSet<String>()

    /** The leader's name, or null while unknown. */
    var leader: String? = null
        private set

    private val self: String get() = mc.user.name

    /** You lead it for sure, as far as Hypixel's messages say. */
    val leads: Boolean get() = leader?.equals(self, ignoreCase = true) == true

    /** Nothing says that you are in a party. Also the case when you joined one before starting the game. */
    val isEmpty: Boolean get() = members.none { !it.equals(self, true) }

    operator fun contains(name: String): Boolean = members.any { it.equals(name, true) }

    /** False only when somebody else is known to lead the party. */
    val mayLead: Boolean get() = leader?.equals(self, ignoreCase = true) != false

    fun init() {
        // Also sent for messages that Chat Bloat hides.
        on<MessageEvent.Chat> { message.lines().forEach { onLine(it.trim()) } }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> mc.execute(::clear) }
    }

    /** The party member whose name starts with [text], or [text] itself. */
    fun findMember(text: String): String =
        members.firstOrNull { it.equals(text, true) } ?: members.singleOrNull { it.startsWith(text, true) } ?: text

    private fun clear() {
        members.clear()
        leader = null
    }

    private fun onLine(line: String) {
        if ("arty" !in line && !line.startsWith("Kicked ")) return
        joinedSelf.find(line)?.let {
            clear()
            leader = it.groupValues[1]
            members += it.groupValues[1]
            members += self
            return
        }
        finderJoined.find(line)?.let {
            // You joined somebody else's group.
            if (it.groupValues[1].equals(self, true)) clear()
            members += it.groupValues[1]
            return
        }
        // Only the leader can do that.
        if (finderQueued.matches(line)) {
            leader = self
            members += self
            return
        }
        joined.find(line)?.let { members += it.groupValues[1]; return }
        left.firstNotNullOfOrNull { it.find(line) }?.let { members -= it.groupValues[1]; return }
        transferLeave.find(line)?.let {
            leader = it.groupValues[1]
            members += it.groupValues[1]
            members -= it.groupValues[2]
            return
        }
        transferBy.find(line)?.let { leader = it.groupValues[1]; members += it.groupValues[1]; return }
        promoted.find(line)?.let { leader = it.groupValues[2]; members += it.groupValues[2]; return }
        // Your invite creates the party if there was none. Others can invite too ("All Invite"), so that says nothing.
        invited.find(line)?.let {
            if (members.isEmpty() && it.groupValues[1].equals(self, true)) leader = self
            members += it.groupValues[1]
            return
        }
        leaderState.find(line)?.let { leader = it.groupValues[1]; return }
        listLine.find(line)?.let { match ->
            val names = match.groupValues[2].split('●').mapNotNull { member.find(it.trim())?.groupValues?.get(1) }
            if (match.groupValues[1] == "Leader") {
                clear()
                leader = names.firstOrNull()
            }
            members += names
            return
        }
        partyWith.find(line)?.let { match ->
            members += match.groupValues[1].split(", ").mapNotNull { member.find(it.trim())?.groupValues?.get(1) }
            return
        }
        if (ended.any { it.matches(line) }) clear()
    }
}
