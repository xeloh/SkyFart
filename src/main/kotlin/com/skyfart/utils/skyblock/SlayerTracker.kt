/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam

/**
 * The player's SkyBlock Slayer quest: whether one is active, its boss type (the sidebar line under "Slayer Quest")
 * and when the boss spawned, was killed or the quest failed.
 *
 * Detection as in DulkirMod-Fabric's ScoreBoardUtils and slayer events (MPL-2.0): the boss spawn is the wither shoot
 * sound Hypixel plays at pitch 0.6984127 and volume 0.5, kills and fails are the "SLAYER QUEST COMPLETE!" and
 * "SLAYER QUEST FAILED!" chat lines. Added: the sidebar's "Slay the boss!" line as a fallback spawn signal, and
 * "SLAYER BOSS SLAIN!" as a kill signal.
 */
object SlayerTracker {
    private const val SPAWN_PITCH = 0.6984127f
    private const val SPAWN_VOLUME = 0.5f

    var questActive = false
        private set

    /** The boss line of the quest, e.g. "Inferno Demonlord IV". */
    var bossType = ""
        private set

    /** System time the current boss spawned, or 0 when no boss is up. */
    var spawnedAt = 0L
        private set

    val inBoss: Boolean get() = spawnedAt != 0L

    private val spawnListeners = ArrayList<(String) -> Unit>()
    private val killListeners = ArrayList<(type: String, millis: Long) -> Unit>()

    fun onSpawn(listener: (type: String) -> Unit) {
        spawnListeners += listener
    }

    /** [listener] gets the boss type and the time from spawn to kill in ms. */
    fun onKill(listener: (type: String, millis: Long) -> Unit) {
        killListeners += listener
    }

    private var tick = 0
    private var lastEnd = 0L

    /** After a kill or fail the sidebar can still say "Slay the boss!" for a moment. */
    private const val SIDEBAR_GRACE_MS = 5000L

    fun init() {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (++tick % 20 == 0) readSidebar()
        }
        ClientReceiveMessageEvents.GAME.register { message, overlay -> if (!overlay) onChat(message) }
    }

    private fun onChat(message: Component) {
        val text = ChatFormatting.stripFormatting(message.string)?.trim() ?: return
        when {
            text == "SLAYER QUEST COMPLETE!" || text == "NICE! SLAYER BOSS SLAIN!" -> killed()
            text == "SLAYER QUEST FAILED!" -> {
                spawnedAt = 0L
                lastEnd = System.currentTimeMillis()
            }
        }
    }

    private fun killed() {
        val at = spawnedAt
        if (at == 0L) return
        spawnedAt = 0L
        lastEnd = System.currentTimeMillis()
        val millis = lastEnd - at
        killListeners.forEach { it(bossType, millis) }
    }

    private fun spawned() {
        if (inBoss) return
        spawnedAt = System.currentTimeMillis()
        spawnListeners.forEach { it(bossType) }
    }

    /** Called for every sound packet (`ClientPacketListenerMixin`). */
    @JvmStatic
    fun onSound(packet: ClientboundSoundPacket) {
        if (!questActive) return
        if (packet.sound.value() != SoundEvents.WITHER_SHOOT || packet.pitch != SPAWN_PITCH || packet.volume != SPAWN_VOLUME) return
        spawned()
    }

    private fun readSidebar() {
        val lines = sidebarLines()
        val index = lines.indexOfFirst { it.contains("Slayer Quest") }
        questActive = index >= 0
        if (!questActive) {
            spawnedAt = 0L
            return
        }
        lines.getOrNull(index + 1)?.let { bossType = it }
        val recentlyEnded = System.currentTimeMillis() - lastEnd < SIDEBAR_GRACE_MS
        if (!recentlyEnded && lines.drop(index + 1).take(3).any { it.contains("Slay the boss!") }) spawned()
    }

    /** The sidebar's lines from top to bottom, without formatting codes. */
    fun sidebarLines(): List<String> {
        val scoreboard = mc.level?.scoreboard ?: return emptyList()
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return emptyList()
        return scoreboard.listPlayerScores(objective)
            .sortedByDescending { it.value() }
            .mapNotNull { entry ->
                val team = scoreboard.getPlayersTeam(entry.owner())
                val line = PlayerTeam.formatNameForTeam(team, Component.literal(entry.owner())).string
                ChatFormatting.stripFormatting(line)?.trim()
            }
    }
}
