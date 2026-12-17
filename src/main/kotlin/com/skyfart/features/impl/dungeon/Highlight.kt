/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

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
import com.skyfart.utils.Colors
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.renderPos
import com.skyfart.utils.addVec
import com.skyfart.utils.renderBoundingBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player

object Highlight : Module(
    name = "Starred Mobs & Teammates",
    category = Category.DUNGEONS,
    description = "Boxes around starred mobs and teammates in their class color. Drawn only, hitboxes stay as they are."
) {
    private val highlightStar by BooleanSetting("Highlight Starred Mobs", true, desc = "Highlights starred dungeon mobs.")
    private val color by ColorSetting("Highlight color", Colors.WHITE, true, desc = "The color of the highlight.")
    private val renderStyle by SelectorSetting("Render Style", BoxStyle.OUTLINE, desc = "Style of the box.")
    private val hideNonNames by BooleanSetting("Hide non-starred names", true, desc = "Hides names of entities that are not starred.")

    private val teammateClassGlow by BooleanSetting("Teammate Class Glow", true, desc = "Highlights dungeon teammates based on their class color.")

    private val starDepth get() = optional("Starred Through Walls")
    private val teammateBox by BooleanSetting("Teammate Boxes", false, desc = "Draws a box around each teammate in their class color.")
    private val teammateThroughWalls get() = optional("Teammates Through Walls")
    private val teammateNames by BooleanSetting("Teammate Names", false, desc = "Shows class and name over teammates, at a readable size from afar.")

    private val dungeonMobSpawns = hashSetOf("Lurker", "Dreadlord", "Souleater", "Zombie", "Skeleton", "Skeletor", "Sniper", "Super Archer", "Spider", "Fels", "Withermancer", "Lost Adventurer", "Angry Archaeologist", "Frozen Adventurer")
    // https://regex101.com/r/QQf502/2
    private val starredRegex = Regex("^.*✯ .*\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?.?❤$")

    private val highlighted = HashMap<ArmorStand, Entity>()
    private val hiddenTags = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()

    init {
        on<TickEvent.End> {
            if ((!highlightStar && !hideNonNames) || !DungeonUtils.inClear) return@on

            for (e in level.entitiesForRendering()) {
                if (e !is ArmorStand || !e.isAlive || e in highlighted || e.id in hiddenTags) continue
                val name = e.customName?.string ?: continue

                val isStarred = '✯' in name && starredRegex.matches(name)
                val hide = hideNonNames && e.isInvisible && !isStarred
                if (!hide && !(highlightStar && isStarred)) continue
                if (dungeonMobSpawns.none { it in name }) continue

                if (hide) hiddenTags.add(e.id)
                else level.getEntities(e, e.boundingBox.move(0.0, -1.0, 0.0)) { isValidEntity(it) }.firstOrNull()?.let { highlighted[e] = it }
            }
            highlighted.values.removeIf { !it.isAlive }
        }

        on<RenderExtractEvent> {
            if (!highlightStar || !DungeonUtils.inClear) return@on

            highlighted.values.forEach { entity ->
                if (entity.isAlive) drawStyledBox(entity.renderBoundingBox, color, renderStyle, !starDepth)
            }
        }

        on<RenderExtractEvent> {
            if ((!teammateBox && !teammateNames) || !DungeonUtils.inDungeons) return@on
            DungeonUtils.dungeonTeammatesNoSelf.forEach { teammate ->
                val entity = teammate.entity?.takeIf { it.isAlive && !teammate.isDead } ?: return@forEach
                if (teammateBox) drawStyledBox(entity.renderBoundingBox, teammate.clazz.color, BoxStyle.OUTLINE, !teammateThroughWalls)
                if (teammateNames) {
                    val distance = mc.player?.distanceTo(entity) ?: return@forEach
                    drawText("§${teammate.clazz.colorCode}[${teammate.clazz.name.first()}] ${teammate.name}", entity.renderPos.addVec(y = entity.bbHeight + 0.8), (distance * 0.06f).coerceIn(1f, 6f), false)
                }
            }
        }

        on<LevelEvent.Load> {
            highlighted.clear()
            hiddenTags.clear()
        }
    }

    private fun isValidEntity(entity: Entity): Boolean =
        when (entity) {
            is ArmorStand -> false
            is WitherBoss -> false
            is Player -> entity.uuid.version() == 2 && entity != mc.player
            else -> !entity.isInvisible
        }

    /** Non-starred name tags are only left out when drawing (`EntityRendererEventsMixin`); the entities stay. */
    @JvmStatic
    fun shouldHideTag(entity: Entity): Boolean = enabled && hideNonNames && entity is ArmorStand && entity.id in hiddenTags && DungeonUtils.inClear

    @JvmStatic
    fun getTeammateColor(entity: Entity): Int? {
        if (!enabled || !teammateClassGlow || !DungeonUtils.inDungeons || entity !is Player) return null
        val name = entity.gameProfile.name
        return DungeonUtils.dungeonTeammates.find { it.name == name }?.clazz?.color?.rgba
    }
}
