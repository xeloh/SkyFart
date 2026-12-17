/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.utils.handlers.TickTask
import com.skyfart.utils.noControlCodes
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Giant
import net.minecraft.world.entity.monster.cubemob.MagmaCube
import net.minecraft.world.phys.Vec3
import kotlin.jvm.optionals.getOrNull

object KuudraUtils {

    inline val inKuudra get() = LocationUtils.isCurrentArea(Island.Kuudra)

    fun freshTimeLeft(freshedAt: Long): Long = 10_000L - (System.currentTimeMillis() - freshedAt)
    val activeFresherCount: Int get() = freshers.values.count { freshTimeLeft(it) > 0 }
    val freshers: MutableMap<String, Long> = mutableMapOf()
    val giantZombies: ArrayList<Giant> = arrayListOf()
    var kuudraEntity: MagmaCube? = null
        private set
    var phase = 0
        private set

    val buildingPiles = arrayListOf<ArmorStand>()
    var playersBuildingAmount = 0
        private set
    var buildDonePercentage = 0
        private set

    var kuudraTier: Int = 0
        private set

    /** For `/sf dev`. */
    internal fun spoofTier(tier: Int) {
        kuudraTier = tier
    }

    private val ownFreshRegex =
        Regex("^Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!$")
    private val buildRegex = Regex("Building Progress (\\d+)% \\((\\d+) Players Helping\\)")
    private val partyFreshRegex = Regex("^Party > (\\[[^]]*?])? ?(\\w{1,16}): FRESH$")
    private val tierRegex = Regex("Kuudra's Hollow \\(T(\\d)\\)$")
    private val progressRegex = Regex("PROGRESS: (\\d+)%")

    /** The pre spot you stand at when Elle leaves for the platform. */
    fun preSpot(): Supply {
        val position = mc.player?.blockPosition() ?: return Supply.None
        return when {
            Supply.Triangle.pickUpSpot.closerThan(position, 15.0) -> Supply.Triangle
            Supply.X.pickUpSpot.closerThan(position, 30.0) -> Supply.X
            Supply.Equals.pickUpSpot.closerThan(position, 15.0) -> Supply.Equals
            Supply.Slash.pickUpSpot.closerThan(position, 15.0) -> Supply.Slash
            else -> Supply.None
        }
    }

    /** Which crate of [preSpot]'s player did not spawn, its own one or the second, when the giants are there. */
    fun missingCrate(preSpot: Supply): Supply? {
        fun spawned(supply: Supply, distance: Double) = giantZombies.any { supply.pickUpSpot.closerToCenterThan(Vec3(it.x, 76.0, it.z), distance) }
        if (preSpot == Supply.None) return null
        if (!spawned(preSpot, 18.0)) return preSpot
        return when (preSpot) {
            Supply.Triangle -> Supply.Shop.takeUnless { spawned(it, 18.0) }
            Supply.X -> Supply.xCannon.takeUnless { spawned(it, 16.0) }
            Supply.Slash -> Supply.Square.takeUnless { spawned(it, 20.0) }
            else -> null
        }
    }

    init {
        TickTask(10) {
            if (!inKuudra) return@TickTask
            val entities = mc.level?.entitiesForRendering() ?: return@TickTask

            giantZombies.clear()
            buildingPiles.clear()

            entities.forEach { entity ->
                when (entity) {
                    is Giant ->
                        if (entity.mainHandItem.hoverName.string.endsWith("Head")) giantZombies.add(entity)

                    is MagmaCube ->
                        if (entity.size == 30 && entity.getAttributeBaseValue(Attributes.MAX_HEALTH) == 100000.0)
                            kuudraEntity = entity

                    is ArmorStand -> {
                        if (entity.name.string.matches(progressRegex)) buildingPiles.add(entity)

                        if (phase == 2) {
                            buildRegex.find(entity.name.string)?.let {
                                playersBuildingAmount = it.groupValues[2].toIntOrNull() ?: 0
                                buildDonePercentage = it.groupValues[1].toIntOrNull() ?: 0
                            }
                        }
                        if (phase != 1 || entity.name.string != "✓ SUPPLIES RECEIVED ✓") return@forEach
                        val x = entity.x.toInt()
                        val z = entity.z.toInt()
                        when (x) {
                            -98 if z == -112 -> Supply.Shop.isActive = false
                            -98 if z == -99 -> Supply.Equals.isActive = false
                            -110 if z == -106 -> Supply.xCannon.isActive = false
                            -106 if z == -112 -> Supply.X.isActive = false
                            -94 if z == -106 -> Supply.Triangle.isActive = false
                            -106 if z == -99 -> Supply.Slash.isActive = false
                        }
                    }
                }
            }
        }

        on<MessageEvent.Chat> {
            if (!inKuudra) return@on

            when (message) {
                "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!" -> phase = 1
                "[NPC] Elle: OMG! Great work collecting my supplies!" -> phase = 2
                "[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!" -> phase = 3
                "[NPC] Elle: POW! SURELY THAT'S IT! I don't think he has any more in him!" -> phase = 4
            }

            partyFreshRegex.find(message)?.groupValues?.get(2)?.let { playerName ->
                freshers[playerName] = System.currentTimeMillis()
            }

            ownFreshRegex.find(message)?.let {
                freshers[mc.player?.name?.string ?: "self"] = System.currentTimeMillis()
            }
        }

        onReceive<ClientboundSetPlayerTeamPacket> {
            if (!inKuudra) return@onReceive
            val teamLine = parameters.getOrNull() ?: return@onReceive
            val text = teamLine.playerPrefix.string.plus(teamLine.playerSuffix.string).noControlCodes

            tierRegex.find(text)?.groupValues?.get(1)?.let { kuudraTier = it.toInt() }
        }

        on<LevelEvent.Load> {
            Supply.entries.forEach { it.isActive = true }
            playersBuildingAmount = 0
            buildDonePercentage = 0
            buildingPiles.clear()
            giantZombies.clear()
            kuudraEntity = null
            freshers.clear()
            kuudraTier = 0
            phase = 0
        }
    }
}
