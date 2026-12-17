/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.DropdownSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.OrderSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.*
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.PersonalBest
import com.skyfart.utils.center
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.render.drawText
import com.skyfart.utils.render.drawTracer
import com.skyfart.utils.render.drawWireFrameBox
import com.skyfart.utils.renderPos
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import com.skyfart.utils.toFixed
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.world.entity.EntityTypes
import java.util.concurrent.CopyOnWriteArrayList

object WitherDragons : Module(
    name = "Wither Dragons",
    category = Category.DUNGEONS,
    description = "Tools for managing M7 dragons timers, boxes, priority, health and alerts."
) {
    private val dragonTimerDropDown by DropdownSetting("Dragon Timer Dropdown", desc = "Shows settings for the M7 dragon spawn timer.")
    private val dragonTimer by BooleanSetting("Dragon Timer", true, desc = "Displays a timer for when M7 dragons spawn.").withDependency { dragonTimerDropDown }
    private val dragonTimerStyle by SelectorSetting("Timer Style", TimerStyle.MILLISECONDS, desc = "The style of the dragon timer.").withDependency { dragonTimer && dragonTimerDropDown }
    private val showSymbol by BooleanSetting("Timer Symbol", true, desc = "Displays a symbol for the timer.").withDependency { dragonTimer && dragonTimerDropDown }
    private val hud by TextHUD("Dragon Timer HUD", "Displays the dragon timer in the HUD.", example = { "§5P §a4.5s" }) {
        priorityDragon?.takeIf { it.timeToSpawn > 0 }?.let { "§${it.colorCode}${it.name.first()}: ${getDragonTimer(it.timeToSpawn)}" }
    }.withDependency { dragonTimerDropDown }

    private val dragonBoxes by BooleanSetting("Dragon Boxes", true, desc = "Displays boxes for where M7 dragons spawn.")
    private val dragonTracers by BooleanSetting("Target Tracer", true, desc = "Draws a line to priority spawning dragon.")

    private val dragonAlerts by DropdownSetting("Dragon Alerts Dropdown", desc = "Shows chat alert settings for dragon deaths and spawns.")
    val dragonTitle by BooleanSetting("Dragon Title", true, desc = "Displays a title for spawning dragons.").withDependency { dragonAlerts }
    val sendTime by BooleanSetting("Send Dragon Time Alive", true, desc = "Sends a message when a dragon dies with the time it was alive.").withDependency { dragonAlerts }
    val sendSpawned by BooleanSetting("Send Dragon Spawned", true, desc = "Sends a message when a dragon has spawned.").withDependency { dragonAlerts }
    val sendSpray by BooleanSetting("Send Ice Sprayed", true, desc = "Sends a message when a dragon has been ice sprayed.").withDependency { dragonAlerts }

    private val priorityDropDown by DropdownSetting(PRIORITY, desc = "DEPRECATED: dragons no longer spawn in pairs on Hypixel, so there is nothing left to choose between. Still works if several spawn. Shows settings for which dragon the timer HUD, tracer and title point at when several are spawning.")
    val priorityMode by SelectorSetting("Priority Mode", DragonPriority.Mode.STANDARD, desc = "DEPRECATED, see above. Standard: by class. Archer and Tank: Purple, Blue, Red, Green, Orange. Berserk, Healer and Mage: Orange, Green, Red, Blue, Purple. First Spawned: the one that started spawning first. My Order: the highest one in your list.").withDependency { priorityDropDown }
    val priorityOrder by OrderSetting("Priority Order", DragonPriority.DEFAULT_ORDER, desc = "Which dragon to take first.", label = ::coloredName).withDependency { priorityDropDown && priorityMode == DragonPriority.Mode.MY_ORDER }
    val normalPower by NumberSetting("Normal Power", 0, 0..32, desc = "Power needed to split. With less, everyone takes Red, Orange, Blue, Purple, Green.").withDependency { standardShown }
    val easyPower by NumberSetting("Easy Power", 0, 0..32, desc = "Power needed to split when one of the dragons is Purple.").withDependency { standardShown }
    val soloDebuff by SelectorSetting("Purple Solo Debuff", DragonPriority.SoloDebuff.TANK, desc = "The class that debuffs Purple alone together with Archer; the other one helps Berserk and Mage. Healer swaps the two.").withDependency { standardShown }
    val soloDebuffOnAll by BooleanSetting("Solo Debuff on All Splits", false, desc = "Same as Purple Solo Debuff, but for every pair of dragons.").withDependency { standardShown }
    val paulBuff by BooleanSetting("Paul Buff", false, desc = "Counts your power blessings 1.25 times.").withDependency { standardShown }
    internal const val PRIORITY = "Dragon Priority (DEPRECATED)"
    private val standardShown get() = priorityDropDown && priorityMode == DragonPriority.Mode.STANDARD

    private val dragonHealth by BooleanSetting("Dragon Health", true, desc = "Displays the health of M7 dragons.")
    private val noHitTint by BooleanSetting("No Hit Tint", true, desc = "Removes the red flash dragons get when hit while in floor 7.")

    /** Written by packets and read while rendering. */
    val spawnOrder = CopyOnWriteArrayList<WitherDragonsEnum>()
    val priorityDragon: WitherDragonsEnum? get() = DragonPriority.find(spawnOrder)

    val dragonPBs = PersonalBest(this, "DragonPBs")

    @JvmStatic
    fun shouldHideHitTint(): Boolean = enabled && noHitTint && DungeonUtils.isFloor(7)

    init {
        onReceive<ClientboundLevelParticlesPacket> {
            if (DungeonUtils.getF7Phase() == M7Phases.P5) handleSpawnPacket(this)
        }

        on<EntityEvent.SetItemSlot> {
            if (DungeonUtils.getF7Phase() == M7Phases.P5) DragonCheck.dragonSprayed(this)
        }

        on<EntityEvent.Add> {
            if (DungeonUtils.getF7Phase() == M7Phases.P5 && entity.type == EntityTypes.ENDER_DRAGON) DragonCheck.dragonSpawn(this)
        }

        on<EntityEvent.SetData> {
            if (DungeonUtils.getF7Phase() == M7Phases.P5) DragonCheck.dragonUpdate(this)
        }

        on<BlockUpdateEvent> {
            if (DungeonUtils.getF7Phase() == M7Phases.P5 && updated.isAir)
                WitherDragonsEnum.entries.find { it.statuePos == pos }?.setDead(false)
        }

        on<TickEvent.Server> {
            WitherDragonsEnum.entries.forEach {
                if (it.state == WitherDragonState.SPAWNING && ServerTick.now > it.spawnTick) it.setAlive(null)
            }
        }

        on<RenderExtractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5) return@on

            if (dragonHealth) {
                DragonCheck.dragonHealthMap.forEach { (_, data) ->
                    if (data.second > 0) drawText(colorHealth(data.second), data.first.renderPos, 5f, false)
                }
            }

            WitherDragonsEnum.entries.forEach { dragon ->
                if (dragonTimer && dragon.timeToSpawn > 0) {
                    drawText(
                        "§${dragon.colorCode}${dragon.name.first()}: ${getDragonTimer(dragon.timeToSpawn)}",
                        dragon.spawnPos.center, 5f, false
                    )
                }

                if (dragonBoxes && dragon.state != WitherDragonState.DEAD)
                    drawWireFrameBox(dragon.aabbDimensions, dragon.color, depth = true)
            }

            priorityDragon?.let { dragon ->
                if (dragonTracers && dragon.state == WitherDragonState.SPAWNING)
                    mc.player?.let { drawTracer(dragon.spawnPos.center, dragon.color, true) }
            }
        }

        on<LevelEvent.Load> {
            DragonCheck.dragonHealthMap.clear()
            WitherDragonsEnum.reset()
        }
    }

    private fun coloredName(dragon: WitherDragonsEnum) = "§${dragon.colorCode}${dragon.name}"

    private fun getDragonTimer(spawnTime: Int): String = when {
        spawnTime <= 20 -> "§c"
        spawnTime <= 60 -> "§e"
        else -> "§a"
    } + when (dragonTimerStyle) {
        TimerStyle.MILLISECONDS -> "${spawnTime * 50}${if (showSymbol) "ms" else ""}"
        TimerStyle.SECONDS -> "${(spawnTime / 20f).toFixed(1)}${if (showSymbol) "s" else ""}"
        TimerStyle.TICKS -> "${spawnTime}${if (showSymbol) "t" else ""}"
    }

    enum class TimerStyle { MILLISECONDS, SECONDS, TICKS }

    private fun colorHealth(health: Float): String {
        return when {
            health >= 750_000_000 -> "§a${formatHealth(health)}"
            health >= 500_000_000 -> "§e${formatHealth(health)}"
            health >= 250_000_000 -> "§6${formatHealth(health)}"
            else -> "§c${formatHealth(health)}"
        }
    }

    private fun formatHealth(health: Float): String {
        return when {
            health >= 1_000_000_000 -> "${(health / 1_000_000_000).toFixed(1)}b"
            health >= 1_000_000 -> "${(health / 1_000_000).toFixed(1)}m"
            health >= 1_000 -> "${(health / 1_000).toFixed(1)}k"
            else -> "${health.toInt()}"
        }
    }
}
