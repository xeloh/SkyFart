/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.render.WorldRenderer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * Replaces the block you look at's thin black outline with a wireframe in your own color and thickness, with an
 * optional translucent fill.
 *
 * Ported from DulkirMod-Fabric's Custom Block Outline (MPL-2.0): vanilla's outline is cancelled in
 * BEFORE_BLOCK_OUTLINE and redrawn. Changed: each box of the block's shape is drawn (DulkirMod draws only the
 * bounding box), and the fill is new.
 */
object BlockOutline : Module(
    name = "Block Outline",
    category = Category.RENDER,
    description = "Custom color, thickness and fill for the outline of the block you look at.",
) {
    private val color by ColorSetting("Color", Color(255, 255, 255, 0.85f), allowAlpha = true, desc = "Outline color.")
    private val thickness by NumberSetting("Thickness", 3f, 1.0..10.0, 0.5, desc = "Line width in pixels.", unit = "px")
    private val fill by BooleanSetting("Fill", false, desc = "Fills the faces of the block with a translucent color.")
    private val fillColor by ColorSetting("Fill Color", Color(255, 255, 255, 0.15f), allowAlpha = true, desc = "Face color.")
        .withDependency { fill }
    private val boundsOnly by BooleanSetting("Bounding Box Only", false, desc = "One box around the whole block instead of each part of its shape (stairs, fences).")

    private const val MAX_FRESH_NANOS = 100_000_000L
    private const val MAX_PARTS = 16

    private var pos: BlockPos? = null
    private var shape: VoxelShape? = null
    private var seenAt = 0L

    init {
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register { _, outline ->
            if (!enabled) return@register true
            pos = outline.pos()
            shape = outline.shape()
            seenAt = System.nanoTime()
            false
        }
        WorldRenderer.onRender {
            if (!enabled || System.nanoTime() - seenAt > MAX_FRESH_NANOS) return@onRender
            val at = pos ?: return@onRender
            val outline = shape ?: return@onRender
            if (outline.isEmpty) return@onRender
            val parts = outline.toAabbs()
            val boxes: List<AABB> = if (boundsOnly || parts.size > MAX_PARTS) listOf(outline.bounds()) else parts
            for (box in boxes) {
                val world = box.move(at)
                if (fill) filledBox(world, fillColor)
                wireBox(world, color, thickness)
            }
        }
    }
}
