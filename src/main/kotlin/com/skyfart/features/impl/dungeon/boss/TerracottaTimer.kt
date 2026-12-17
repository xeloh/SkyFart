/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.events.BlockUpdateEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.center
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.toFixed
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.FlowerPotBlock

object TerracottaTimer : Module(
    name = "Terracotta Timer",
    category = Category.DUNGEONS,
    description = "Displays the time until the terracotta respawns."
) {
    private data class Terracotta(val pos: BlockPos, val spawnTick: Long)
    private val terracottaSpawning = ArrayList<Terracotta>()

    init {
        on<BlockUpdateEvent> {
            if (DungeonUtils.isFloor(6) && DungeonUtils.inBoss && updated.block is FlowerPotBlock && terracottaSpawning.none { it.pos == pos && it.spawnTick > ServerTick.now })
                terracottaSpawning.add(Terracotta(pos.immutable(), ServerTick.now + if (DungeonUtils.floor?.isMM == true) 240 else 300))
        }

        on<RenderExtractEvent> {
            if (!DungeonUtils.inBoss || !DungeonUtils.isFloor(6) || terracottaSpawning.isEmpty()) return@on
            terracottaSpawning.removeIf { it.spawnTick <= ServerTick.now }
            terracottaSpawning.forEach {
                val time = (it.spawnTick - ServerTick.now) / 20f
                drawText("§${getColor(time)}${time.toFixed()}s", it.pos.center, 2f, false)
            }
        }

        on<LevelEvent.Load> {
            terracottaSpawning.clear()
        }
    }

    private fun getColor(time: Float): Char {
        return when {
            time > 5f -> 'a'
            time > 2f -> '6'
            else -> 'c'
        }
    }
}
