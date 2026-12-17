package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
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
import com.skyfart.utils.alert
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.render.drawTracer
import com.skyfart.utils.renderBoundingBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.monster.Ghast
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB

/**
 * Boxes around Thorn, the Spirit Bow on the ground and the Spirit Bear in F4/M4. How they are recognized comes from
 * LayBalt-QOL's F4 Features (The Unlicense). The bear's timer is the Spirit Bear module.
 */
object ThornFight : Module(
    name = "Thorn & Spirit ESP",
    category = Category.DUNGEONS,
    description = "F4/M4: shows Thorn, the dropped Spirit Bow and the Spirit Bear."
) {
    private val thorn by BooleanSetting("Thorn ESP", true, desc = "Boxes Thorn.")
    private val thornColor by ColorSetting("Thorn Color", Color(255, 85, 85, 0.8f), true, desc = "Color of Thorn's box.").withDependency { thorn }
    private val bow by BooleanSetting("Spirit Bow ESP", true, desc = "Boxes the Spirit Bow on the ground.")
    private val bowColor by ColorSetting("Bow Color", Color(255, 170, 0, 0.8f), true, desc = "Color of the bow's box.").withDependency { bow }
    private val bowTracer by BooleanSetting("Bow Tracer", true, desc = "Draws a line to the bow.").withDependency { bow }
    private val bowAlert by BooleanSetting("Bow Alert", true, desc = "Title and sound when the bow drops.").withDependency { bow }
    private val bear by BooleanSetting("Spirit Bear ESP", true, desc = "Boxes the Spirit Bear.")
    private val bearColor by ColorSetting("Bear Color", Color(170, 0, 170, 0.8f), true, desc = "Color of the bear's box.").withDependency { bear }
    private val style by SelectorSetting("Style", BoxStyle.OUTLINE, desc = "How the boxes are drawn.")
    private val throughWalls get() = optional("Through Walls")

    private var thornEntity: Entity? = null
    private var bowEntity: Entity? = null
    private var bearEntity: Entity? = null

    init {
        on<TickEvent.End> {
            val hadBow = bowEntity != null
            reset()
            if (!DungeonUtils.isFloor(4) || !DungeonUtils.inBoss) return@on
            for (entity in level.entitiesForRendering()) {
                if (!entity.isAlive) continue
                when (entity) {
                    is Ghast -> thornEntity = entity
                    is Player -> if (entity.gameProfile.name.startsWith("spirit bear", true)) bearEntity = entity
                    is ArmorStand -> if (entity.mainHandItem.let { !it.isEmpty && it.hoverName.string == "Bow" }) bowEntity = entity
                }
            }
            if (bowAlert && bow && !hadBow && bowEntity != null) alert("§6Spirit Bow Dropped!")
        }

        on<RenderExtractEvent> {
            if (thorn) thornEntity?.let { drawStyledBox(it.renderBoundingBox, thornColor, style, !throughWalls) }
            if (bear) bearEntity?.let { drawStyledBox(it.renderBoundingBox, bearColor, style, !throughWalls) }
            if (bow) bowEntity?.let {
                val position = it.position()
                drawStyledBox(AABB.ofSize(position.add(0.0, 0.75, 0.0), 1.0, 1.0, 1.0), bowColor, style, !throughWalls)
                drawText("§6Spirit Bow", position.add(0.0, 1.8, 0.0), 1.5f, !throughWalls)
                if (bowTracer) drawTracer(position.add(0.0, 0.75, 0.0), bowColor, !throughWalls)
            }
        }

        on<LevelEvent.Load> { reset() }
    }

    override fun onDisable() {
        super.onDisable()
        reset()
    }

    private fun reset() {
        thornEntity = null
        bowEntity = null
        bearEntity = null
    }
}
