/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.features.impl.dungeon.boss.WitherDragonsEnum.*
import com.skyfart.utils.skyblock.dungeon.Blessing
import com.skyfart.utils.skyblock.dungeon.DungeonClass
import com.skyfart.utils.skyblock.dungeon.DungeonUtils

/**
 * Which dragon to go for when several are spawning (the settings are in [WitherDragons]).
 *
 * [Mode.STANDARD] follows Odin's power and class based priority, with Healer on the berserk side. Odin removed it in
 * October 2026 (1cf5805), when dragons stopped spawning in pairs, and takes the first one to spawn since; that is
 * [Mode.FIRST_SPAWNED].
 */
object DragonPriority {

    enum class Mode { STANDARD, FIRST_SPAWNED, MY_ORDER }

    enum class SoloDebuff { TANK, HEALER }

    val DEFAULT_ORDER = listOf(Red, Orange, Blue, Purple, Green)
    val ARCHER_ORDER = listOf(Purple, Blue, Red, Green, Orange)
    val BERSERK_ORDER = listOf(Orange, Green, Red, Blue, Purple)

    /** The dragon to go for out of [spawnOrder], the dragons that are spawning or alive, first spawned first. */
    fun find(spawnOrder: List<WitherDragonsEnum>): WitherDragonsEnum? {
        if (WitherDragons.priorityMode == Mode.FIRST_SPAWNED) return spawnOrder.firstOrNull()
        val spawning = spawning(spawnOrder)
        if (spawning.size < 2) return spawning.firstOrNull() ?: spawnOrder.firstOrNull()
        return pick(spawning, DungeonUtils.currentDungeonPlayer.clazz, power())
    }

    fun spawning(spawnOrder: List<WitherDragonsEnum>) = spawnOrder.filter { it.state == WitherDragonState.SPAWNING }

    /** The power blessings as Standard counts them: a Time blessing is worth 2.5. */
    private fun power(): Double =
        Blessing.POWER.current * (if (WitherDragons.paulBuff) 1.25 else 1.0) + (if (Blessing.TIME.current > 0) 2.5 else 0.0)

    internal fun pick(spawning: List<WitherDragonsEnum>, clazz: DungeonClass, power: Double): WitherDragonsEnum {
        if (WitherDragons.priorityMode != Mode.STANDARD) return spawning.minBy(WitherDragons.priorityOrder::indexOf)

        val purple = Purple in spawning
        val split = power >= WitherDragons.normalPower || (purple && power >= WitherDragons.easyPower)
        // Tank debuffs the archer side's dragon alone and Healer helps the berserk side, unless the settings swap them.
        val swapped = WitherDragons.soloDebuff == SoloDebuff.HEALER && (purple || WitherDragons.soloDebuffOnAll)
        val order = when {
            !split -> DEFAULT_ORDER
            clazz == DungeonClass.ARCHER || clazz == (if (swapped) DungeonClass.HEALER else DungeonClass.TANK) -> ARCHER_ORDER
            else -> BERSERK_ORDER
        }
        return spawning.minBy(order::indexOf)
    }
}
