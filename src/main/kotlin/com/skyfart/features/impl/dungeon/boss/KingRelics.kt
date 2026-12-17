/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.BlockInteractEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.SetSlotEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.render.drawCustomBeacon
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.block.Blocks

object KingRelics : Module(
    name = "Relic Timer",
    category = Category.DUNGEONS,
    description = "Times until the King Relics spawn, shows the cauldron for yours and keeps your best time to place each."
) {
    private val relicBeacon by BooleanSetting("Relic Beacon", true, desc = "Draws a beacon at the relic cauldron.")

    private val spawnHud by TextHUD("Relic Spawn Timer", "Time until the relics spawn after Necron dies.", example = { "§dRelics: §f1.50s" }) {
        if (necronDeathTick < 0) return@TextHUD null
        val left = spawnTicks - (ServerTick.now - necronDeathTick)
        if (left > 0) "§dRelics: §f${(left / 20f).toFixed()}s" else null
    }
    private val spawnMessage by BooleanSetting("Spawn Message", true, desc = "Tells you (only you) when the relics have spawned.")

    /** How long the relics took to spawn. Starts at the usual 42 ticks and follows what was seen in your last run. */
    private var spawnTicks: Int by NumberSetting<Int>("Spawn Ticks", 42, 20..200, 1, desc = "Server ticks from Necron's death until the relics spawn. Corrected by itself every run.", unit = "t")
    private var necronDeathTick = -1L

    private var currentRelic: Relic? = null
    private var relicPlaceTick = -1L // tick the relic was picked up, -1 = not yet, -2 = placed

    val relicPBs = PersonalBest(this, "Relics")

    init {
        on<MessageEvent.Chat> {
            if (message == "[BOSS] Necron: All this, for nothing...") necronDeathTick = ServerTick.now
        }

        on<TickEvent.End> {
            if (necronDeathTick < 0) return@on
            val ticks = (ServerTick.now - necronDeathTick).toInt()
            if (ticks > 400) necronDeathTick = -1
            val spawned = level.entitiesForRendering().any { it is ArmorStand && "Relic" in it.getItemBySlot(EquipmentSlot.HEAD).hoverName.string }
            if (!spawned) return@on
            if (ticks in 20..200) spawnTicks = ticks
            necronDeathTick = -1
            if (spawnMessage) modMessage("§dRelics spawned §7after §f${(ticks / 20f).toFixed()}s")
        }

        on<SetSlotEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5 || menu !== mc.player?.inventoryMenu || slotIndex != 44) return@on
            currentRelic = Relic.entries.find { it.id == itemStack.itemId }
            if (currentRelic != null && relicPlaceTick == -1L) relicPlaceTick = ServerTick.now
        }

        on<BlockInteractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5 || relicPlaceTick < 0) return@on
            val relic = currentRelic ?: return@on
            if (pos != relic.cauldronPosition) return@on

            val block = mc.level?.getBlockState(pos)?.block
            if (!block.equalsOneOf(Blocks.CAULDRON, Blocks.ANVIL)) return@on

            relicPBs.time(relic.name, (ServerTick.now - relicPlaceTick) / 20f, message = "§${relic.colorCode}${relic.name} relic §7placed in §6")
            relicPlaceTick = -2
        }

        on<RenderExtractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5 || !relicBeacon) return@on
            currentRelic?.let { drawCustomBeacon("", it.cauldronPosition, it.color, distance = false) }
        }

        on<LevelEvent.Load> {
            relicPlaceTick = -1
            necronDeathTick = -1
            currentRelic = null
        }
    }

    private enum class Relic(
        val id: String,
        val colorCode: Char,
        val color: Color,
        val cauldronPosition: BlockPos
    ) {
        Green("GREEN_KING_RELIC", 'a', Colors.MINECRAFT_GREEN, BlockPos(49, 7, 44)),
        Purple("PURPLE_KING_RELIC", '5', Colors.MINECRAFT_DARK_PURPLE, BlockPos(54, 7, 41)),
        Blue("BLUE_KING_RELIC", 'b', Colors.MINECRAFT_BLUE, BlockPos(59, 7, 44)),
        Orange("ORANGE_KING_RELIC", '6', Colors.MINECRAFT_GOLD, BlockPos(57, 7, 42)),
        Red("RED_KING_RELIC", 'c', Colors.MINECRAFT_RED, BlockPos(51, 7, 42))
    }
}
