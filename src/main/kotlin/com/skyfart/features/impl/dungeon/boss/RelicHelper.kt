/*
 * Ported from the passive part of LayBalt-QOL's M7 Relics (The Unlicense), partly from Odin (BSD-3-Clause, Copyright (c)
 * 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.Colors
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.drawFilledOutlineBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.render.drawTracer
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import com.skyfart.utils.toFixed
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

/** Shows relics and cauldrons. Spawn timer and your own best times are in [KingRelics]. */
object RelicHelper : Module(
    name = "M7 Relic Helper",
    category = Category.DUNGEONS,
    description = "Shows the relics of M7's last phase, the cauldron for the one you carry, and who has placed theirs. It never clicks or turns you.",
) {
    private val relicBoxes by BooleanSetting("Relic Waypoints", true, desc = "Marks every relic that still lies in the arena, in its color.")
    private val cauldronBox by BooleanSetting("Cauldron Box", true, desc = "Marks the cauldron for the relic you carry. Another relic's cauldron turns red while you look at it.")
    private val tracer by BooleanSetting("Cauldron Line", true, desc = "Draws a line to that cauldron.").withDependency { cauldronBox }
    private val placeTimes by BooleanSetting("Place Times", true, desc = "Once all five relics are placed, lists in your chat who placed which and how long after the relics spawned.")

    private val hud by TextHUD("Relic Status", "Which relics are lying around (gray), carried (colored) and placed (check mark).", example = { "§aGreen✔ §5Purple §7Blue §6Orange✔ §7Red" }) {
        if (spawnTick < 0) null
        else KingRelic.entries.joinToString(" ") { relic ->
            when {
                relic in placed -> "${relic.coloredName}✔"
                relic in carriers -> relic.coloredName
                else -> "§7${relic.name}"
            }
        }
    }

    private val pickedUp = Regex("^(\\w{1,16}) picked the Corrupted (\\w{3,6}) Relic!$")

    /** The tick the relics were first seen, or -1. */
    private var spawnTick = -1L

    private val carriers = HashMap<KingRelic, String>()

    /** Seconds from the spawn until each was placed. */
    private val placed = LinkedHashMap<KingRelic, Float>()

    /** Where the relics lie that nobody has taken yet. */
    private var lying: List<Pair<KingRelic, Vec3>> = emptyList()
    private var carried: KingRelic? = null

    init {
        on<LevelEvent.Load> { reset() }

        on<MessageEvent.Chat> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5) return@on
            val (player, color) = pickedUp.find(message)?.destructured ?: return@on
            val relic = KingRelic.entries.find { it.name.equals(color, true) } ?: return@on
            carriers[relic] = player
        }

        on<TickEvent.End> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5) {
                lying = emptyList()
                carried = null
                return@on
            }
            carried = mc.player?.inventory?.getItem(KingRelic.SLOT)?.let(KingRelic::of)

            val stands = level.entitiesForRendering().mapNotNull { entity ->
                if (entity !is ArmorStand) null else KingRelic.of(entity.getItemBySlot(EquipmentSlot.HEAD))?.let { it to entity.position() }
            }
            if (stands.isNotEmpty() && spawnTick < 0) spawnTick = ServerTick.now
            lying = stands.filter { (relic, pos) -> !relic.isAtCauldron(pos) && relic !in carriers }
            for ((relic, pos) in stands) if (relic.isAtCauldron(pos) && relic !in placed) place(relic)
        }

        on<RenderExtractEvent> {
            if (DungeonUtils.getF7Phase() != M7Phases.P5) return@on
            val depth = optional("Depth Check", true)
            if (relicBoxes) for ((relic, pos) in lying) {
                drawFilledOutlineBox(AABB(pos.x - 0.4, pos.y + 1.2, pos.z - 0.4, pos.x + 0.4, pos.y + 2.0, pos.z + 0.4), relic.color.withAlpha(0.6f), depth = depth)
                drawText("${relic.coloredName} Relic", pos.add(0.0, 2.6, 0.0), 1.2f, depth)
            }

            val relic = carried?.takeIf { cauldronBox && it !in placed } ?: return@on
            drawFilledOutlineBox(AABB(relic.cauldron).inflate(0.002), relic.color.withAlpha(0.6f), depth = depth)
            if (tracer) drawTracer(Vec3.atCenterOf(relic.cauldron), relic.color, depth)
            val looking = (mc.hitResult as? BlockHitResult)?.blockPos ?: return@on
            KingRelic.entries.find { it != relic && (it.cauldron == looking || it.cauldron.below() == looking) }
                ?.let { drawFilledOutlineBox(AABB(it.cauldron).inflate(0.004), Colors.MINECRAFT_DARK_RED.withAlpha(0.8f), depth = depth) }
        }
    }

    private fun place(relic: KingRelic) {
        placed[relic] = (ServerTick.now - spawnTick) / 20f
        if (!placeTimes || placed.size < KingRelic.entries.size) return
        modMessage("§dRelics placed §7(after they spawned):")
        for ((each, seconds) in placed) modMessage("${each.coloredName} §7by §f${carriers[each] ?: "?"}§7: §f${seconds.toFixed()}s", "  ")
    }

    private fun reset() {
        spawnTick = -1
        carriers.clear()
        placed.clear()
        lying = emptyList()
        carried = null
    }

    override fun onDisable() {
        super.onDisable()
        reset()
    }
}
