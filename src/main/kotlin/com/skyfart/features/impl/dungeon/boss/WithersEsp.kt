package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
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
import com.skyfart.utils.render.drawTracer
import com.skyfart.utils.renderBoundingBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.world.entity.boss.wither.WitherBoss

/** Boxes the Wither of the current F7/M7 phase. Which Wither is the real one follows LayBalt-QOL's Wither ESP (The Unlicense). */
object WithersEsp : Module(
    name = "Withers ESP",
    category = Category.DUNGEONS,
    description = "F7/M7: boxes Maxor, Storm, Goldor and Necron, each in a color of its own."
) {
    private val maxorColor by ColorSetting("Maxor", Color(150, 60, 255, 0.8f), true, desc = "Color of Maxor's box.")
    private val stormColor by ColorSetting("Storm", Color(0, 208, 255, 0.8f), true, desc = "Color of Storm's box.")
    private val goldorColor by ColorSetting("Goldor", Color(255, 255, 255, 0.8f), true, desc = "Color of Goldor's box.")
    private val necronColor by ColorSetting("Necron", Color(255, 60, 60, 0.8f), true, desc = "Color of Necron's box.")
    private val style by SelectorSetting("Style", BoxStyle.OUTLINE, desc = "How the box is drawn.")
    private val throughWalls get() = optional("Through Walls")
    private val tracer by BooleanSetting("Tracer", false, desc = "Draws a line to the Wither.")

    private var wither: WitherBoss? = null

    init {
        on<TickEvent.End> {
            wither = if (phaseColor() == null) null else level.entitiesForRendering().firstNotNullOfOrNull { entity ->
                // Dungeon decoration Withers are invisible or stuck at 800 invulnerable ticks.
                (entity as? WitherBoss)?.takeIf { it.isAlive && !it.isInvisible && it.invulnerableTicks != 800 }
            }
        }

        on<RenderExtractEvent> {
            val entity = wither ?: return@on
            val color = phaseColor() ?: return@on
            drawStyledBox(entity.renderBoundingBox, color, style, !throughWalls)
            if (tracer) drawTracer(entity.renderBoundingBox.center, color, !throughWalls)
        }

        on<LevelEvent.Load> { wither = null }
    }

    override fun onDisable() {
        super.onDisable()
        wither = null
    }

    private fun phaseColor(): Color? = when (DungeonUtils.getF7Phase()) {
        M7Phases.P1 -> maxorColor
        M7Phases.P2 -> stormColor
        M7Phases.P3 -> goldorColor
        M7Phases.P4 -> necronColor
        else -> null
    }
}
