package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Color
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.renderBoundingBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.world.entity.decoration.ArmorStand

/** Boxes the terminals, devices and levers still to do in Goldor's phase. After LayBalt-QOL's Terminal ESP (The Unlicense). */
object TerminalEsp : Module(
    name = "Terminal ESP",
    category = Category.DUNGEONS,
    description = "F7/M7: boxes the terminals that are still inactive, optionally also devices and levers."
) {
    private val terminals by BooleanSetting("Terminals", true, desc = "Boxes inactive terminals.")
    private val devices by BooleanSetting("Devices", false, desc = "Boxes inactive devices.")
    private val levers by BooleanSetting("Levers", false, desc = "Boxes levers that are not pulled yet.")
    private val color by ColorSetting("Color", Color(255, 255, 255, 0.6f), true, desc = "Color of the boxes.")
    private val style by SelectorSetting("Style", BoxStyle.FILLED_OUTLINE, desc = "How the boxes are drawn.")
    private val throughWalls get() = optional("Through Walls")
    private val labels by BooleanSetting("Labels", false, desc = "Writes what it is over the box.")
    private val distance by NumberSetting("Distance", 60, 10..150, 5, desc = "Only shows what is this close, about one section.", unit = " blocks")

    private var targets: List<Pair<ArmorStand, String>> = emptyList()

    init {
        on<TickEvent.End> {
            val player = mc.player
            if (player == null || DungeonUtils.getF7Phase() != M7Phases.P3) {
                targets = emptyList()
                return@on
            }
            targets = level.entitiesForRendering().mapNotNull { entity ->
                if (entity !is ArmorStand || !entity.isAlive || entity.distanceTo(player) > distance) return@mapNotNull null
                val label = when (entity.customName?.string) {
                    "Inactive Terminal" -> "Terminal".takeIf { terminals }
                    "Inactive Device", "Inactive" -> "Device".takeIf { devices }
                    "Not Activated" -> "Lever".takeIf { levers }
                    else -> null
                }
                label?.let { entity to it }
            }
        }

        on<RenderExtractEvent> {
            for ((entity, label) in targets) {
                // Some of these stands are markers without a size of their own.
                val box = entity.renderBoundingBox.let { if (it.xsize < 0.3) it.inflate(0.4) else it }
                drawStyledBox(box, color, style, !throughWalls)
                if (labels) drawText(label, box.center.add(0.0, box.ysize / 2 + 0.4, 0.0), 1.2f, !throughWalls)
            }
        }

        on<LevelEvent.Load> { targets = emptyList() }
    }

    override fun onDisable() {
        super.onDisable()
        targets = emptyList()
    }
}
