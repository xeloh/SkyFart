/*
 * Ported from LayBalt-QOL (The Unlicense); see THIRD_PARTY_NOTICES.md.
 */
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
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.Colors
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** Shows where to aim at the Sharp Shooter device. You turn and shoot yourself. */
object I4Helper : Module(
    name = "I4 Helper",
    category = Category.DUNGEONS,
    description = "Sharp Shooter device (I4) in F7: shows where to aim now and where best to aim next, while you stand on its plate.",
) {
    private val style by SelectorSetting("Style", BoxStyle.FILLED_OUTLINE, desc = "How the boxes are drawn.")
    private val position by SelectorSetting("Highlight", Spot.BLOCKS, desc = "Blocks marks the terracotta blocks, Aim Points the spot between two blocks where one Terminator shot covers both.")
    private val showNext by BooleanSetting("Show Prediction", true, desc = "Marks a good place for your next arrows. Which block lights up next is random, so it is a guess.")
    private val targetColor by ColorSetting("Target Color", Colors.MINECRAFT_GREEN.withAlpha(0.5f), true, desc = "Color of the block to shoot.")
    private val nextColor by ColorSetting("Prediction Color", Colors.MINECRAFT_YELLOW.withAlpha(0.5f), true, desc = "Color of the prediction.").withDependency { showNext }
    private val doneColor by ColorSetting("Done Color", Colors.MINECRAFT_RED.withAlpha(0.5f), true, desc = "Color of blocks you have shot. Left to Arrows Device while that is on.")

    private val hud by TextHUD("I4 Progress", "How many of the nine blocks are done.", example = { "§aI4: §f4§7/9" }) {
        if (active) "§aI4: §f${device.done.size}§7/${SharpShooter.blocks.size}" else null
    }

    enum class Spot { BLOCKS, AIM_POINTS }

    private val device = SharpShooter()
    private var active = false

    init {
        on<LevelEvent.Load> { stop() }

        on<TickEvent.End> {
            val player = mc.player
            if (player == null || DungeonUtils.getF7Phase() != M7Phases.P3 || !SharpShooter.isOnPlate(player)) return@on stop()
            active = true
            device.update(level)
        }

        on<RenderExtractEvent> {
            if (!active) return@on
            if (!ArrowsDevice.enabled) device.done.forEach { box(it, null, doneColor) }
            val target = device.target ?: return@on
            box(target, device.targetAim, targetColor)
            if (showNext) device.next?.let { box(it, device.nextAim, nextColor) }
        }
    }

    private fun RenderExtractEvent.box(pos: BlockPos, aim: Vec3?, color: Color) {
        val shown = if (aim == null || position == Spot.BLOCKS) pos else BlockPos.containing(aim).below()
        drawStyledBox(AABB(shown).inflate(0.002), color, style, depth = optional("Depth Check", true))
    }

    private fun stop() {
        if (!active) return
        active = false
        device.reset()
    }

    override fun onDisable() {
        super.onDisable()
        stop()
    }
}
