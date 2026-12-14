package com.skyfart.utils.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.utils.Color
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.feature.FeatureFrameContext
import net.minecraft.client.renderer.feature.FeatureRendererType
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.Optional

/**
 * Boxes in the world: wireframes and translucent fills, drawn with or without the depth test ("through walls").
 *
 * Ported from Odin's `RenderUtils`, `CustomRenderType`, `CustomRenderPipelines` and `NoDepthFeatureRenderer`
 * (BSD-3-Clause, Copyright (c) 2025, odtheking). Changes: no order-independent-transparency pipelines (26.3 only),
 * so the same code runs on 26.2 and 26.3; one listener list instead of Odin's event bus.
 *
 * Features register with [onRender] and draw through the [Frame] they are handed once per frame.
 */
object WorldRenderer {

    private val listeners = ArrayList<Frame.() -> Unit>()

    /** Draws with [block] every frame, while the world is rendered. */
    fun onRender(block: Frame.() -> Unit) {
        listeners += block
    }

    fun init() {
        FeatureRendererRegistry.register(NoDepthFeatureRenderer.TYPE) { NoDepthFeatureRenderer() }
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            if (listeners.isEmpty() || mc.level == null) return@register
            val frame = Frame(context)
            for (listener in listeners) {
                runCatching { listener(frame) }.onFailure { SkyFart.logger.error("World render listener failed", it) }
            }
        }
    }

    // --- pipelines and render types

    private val NO_DEPTH = Optional.empty<DepthStencilState>()
    private val TRANSLUCENT = ColorTargetState(BlendFunction.TRANSLUCENT)

    private fun location(name: String) = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "pipeline/$name")

    private val LINES_SEE_THROUGH_PIPELINE: RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withDepthStencilState(NO_DEPTH)
            .withColorTargetState(TRANSLUCENT)
            .withLocation(location("lines_see_through"))
            .build()
    )

    private val QUADS_PIPELINE: RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withColorTargetState(TRANSLUCENT)
            .withCull(false)
            .withLocation(location("quads"))
            .build()
    )

    private val QUADS_SEE_THROUGH_PIPELINE: RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withDepthStencilState(NO_DEPTH)
            .withColorTargetState(TRANSLUCENT)
            .withCull(false)
            .withLocation(location("quads_see_through"))
            .build()
    )

    private val LINES_SEE_THROUGH: RenderType = RenderType.create(
        "skyfart_lines_see_through", RenderSetup.builder(LINES_SEE_THROUGH_PIPELINE).createRenderSetup()
    )

    private val QUADS: RenderType = RenderType.create(
        "skyfart_quads",
        RenderSetup.builder(QUADS_PIPELINE).setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).sortOnUpload().createRenderSetup()
    )

    private val QUADS_SEE_THROUGH: RenderType = RenderType.create(
        "skyfart_quads_see_through", RenderSetup.builder(QUADS_SEE_THROUGH_PIPELINE).sortOnUpload().createRenderSetup()
    )

    private fun Int.isOpaque() = (this ushr 24) == 0xFF

    private fun lineType(seeThrough: Boolean, rgba: Int) = when {
        seeThrough -> LINES_SEE_THROUGH
        rgba.isOpaque() -> RenderTypes.LINES
        else -> RenderTypes.LINES_TRANSLUCENT
    }

    private fun quadType(seeThrough: Boolean) = if (seeThrough) QUADS_SEE_THROUGH else QUADS

    /** Offset that keeps a fill just outside the faces of the block it covers, so it doesn't flicker. */
    private const val FILL_INFLATE = 0.002

    // --- drawing

    /** One frame of world rendering: draw boxes in world coordinates. */
    class Frame internal constructor(private val context: LevelRenderContext) {
        private val camera: Vec3 = mc.gameRenderer.mainCamera().position()

        val partialTick: Float get() = mc.deltaTracker.getGameTimeDeltaPartialTick(false)

        private fun submit(renderType: RenderType, seeThrough: Boolean, renderer: SubmitNodeCollector.CustomGeometryRenderer) {
            val poseStack = context.poseStack()
            val collector = context.submitNodeCollector()
            if (!seeThrough) return collector.submitCustomGeometry(poseStack, renderType, renderer)
            collector.submitCustom(SubmitRenderPhases.SEE_THROUGH_NAME_TAGS, NoDepthSubmit(poseStack.last().copy(), renderType, renderer))
        }

        /** The 12 edges of [box]. [thickness] is in pixels. */
        fun wireBox(box: AABB, color: Color, thickness: Float = 2f, seeThrough: Boolean = false) {
            val rgba = color.rgba
            if (rgba ushr 24 == 0) return
            val x0 = (box.minX - camera.x).toFloat()
            val y0 = (box.minY - camera.y).toFloat()
            val z0 = (box.minZ - camera.z).toFloat()
            val x1 = (box.maxX - camera.x).toFloat()
            val y1 = (box.maxY - camera.y).toFloat()
            val z1 = (box.maxZ - camera.z).toFloat()
            submit(lineType(seeThrough, rgba), seeThrough) { pose, buffer -> lineBox(pose, buffer, x0, y0, z0, x1, y1, z1, rgba, thickness) }
        }

        /** The 6 faces of [box], filled with [color] (use a translucent color). */
        fun filledBox(box: AABB, color: Color, seeThrough: Boolean = false) {
            val rgba = color.rgba
            if (rgba ushr 24 == 0) return
            val e = FILL_INFLATE
            val x0 = (box.minX - e - camera.x).toFloat()
            val y0 = (box.minY - e - camera.y).toFloat()
            val z0 = (box.minZ - e - camera.z).toFloat()
            val x1 = (box.maxX + e - camera.x).toFloat()
            val y1 = (box.maxY + e - camera.y).toFloat()
            val z1 = (box.maxZ + e - camera.z).toFloat()
            submit(quadType(seeThrough), seeThrough) { pose, buffer -> quadBox(pose, buffer, x0, y0, z0, x1, y1, z1, rgba) }
        }
    }

    private fun lineBox(
        pose: PoseStack.Pose, buffer: VertexConsumer,
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        rgba: Int, width: Float,
    ) {
        line(pose, buffer, x0, y0, z0, x1, y0, z0, rgba, width)
        line(pose, buffer, x1, y0, z0, x1, y0, z1, rgba, width)
        line(pose, buffer, x1, y0, z1, x0, y0, z1, rgba, width)
        line(pose, buffer, x0, y0, z1, x0, y0, z0, rgba, width)
        line(pose, buffer, x0, y1, z0, x1, y1, z0, rgba, width)
        line(pose, buffer, x1, y1, z0, x1, y1, z1, rgba, width)
        line(pose, buffer, x1, y1, z1, x0, y1, z1, rgba, width)
        line(pose, buffer, x0, y1, z1, x0, y1, z0, rgba, width)
        line(pose, buffer, x0, y0, z0, x0, y1, z0, rgba, width)
        line(pose, buffer, x1, y0, z0, x1, y1, z0, rgba, width)
        line(pose, buffer, x1, y0, z1, x1, y1, z1, rgba, width)
        line(pose, buffer, x0, y0, z1, x0, y1, z1, rgba, width)
    }

    private fun line(
        pose: PoseStack.Pose, buffer: VertexConsumer,
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        rgba: Int, width: Float,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0
        buffer.addVertex(pose, x0, y0, z0).setColor(rgba).setNormal(pose, dx, dy, dz).setLineWidth(width)
        buffer.addVertex(pose, x1, y1, z1).setColor(rgba).setNormal(pose, dx, dy, dz).setLineWidth(width)
    }

    private fun quadBox(
        pose: PoseStack.Pose, buffer: VertexConsumer,
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        rgba: Int,
    ) {
        val m = pose.pose()
        // -X, +X, -Z, +Z, -Y, +Y
        buffer.addVertex(m, x0, y0, z0).setColor(rgba); buffer.addVertex(m, x0, y0, z1).setColor(rgba)
        buffer.addVertex(m, x0, y1, z1).setColor(rgba); buffer.addVertex(m, x0, y1, z0).setColor(rgba)
        buffer.addVertex(m, x1, y0, z1).setColor(rgba); buffer.addVertex(m, x1, y0, z0).setColor(rgba)
        buffer.addVertex(m, x1, y1, z0).setColor(rgba); buffer.addVertex(m, x1, y1, z1).setColor(rgba)
        buffer.addVertex(m, x0, y0, z0).setColor(rgba); buffer.addVertex(m, x0, y1, z0).setColor(rgba)
        buffer.addVertex(m, x1, y1, z0).setColor(rgba); buffer.addVertex(m, x1, y0, z0).setColor(rgba)
        buffer.addVertex(m, x1, y0, z1).setColor(rgba); buffer.addVertex(m, x1, y1, z1).setColor(rgba)
        buffer.addVertex(m, x0, y1, z1).setColor(rgba); buffer.addVertex(m, x0, y0, z1).setColor(rgba)
        buffer.addVertex(m, x0, y0, z0).setColor(rgba); buffer.addVertex(m, x1, y0, z0).setColor(rgba)
        buffer.addVertex(m, x1, y0, z1).setColor(rgba); buffer.addVertex(m, x0, y0, z1).setColor(rgba)
        buffer.addVertex(m, x0, y1, z1).setColor(rgba); buffer.addVertex(m, x1, y1, z1).setColor(rgba)
        buffer.addVertex(m, x1, y1, z0).setColor(rgba); buffer.addVertex(m, x0, y1, z0).setColor(rgba)
    }

    // --- see-through submits: drawn in the see-through name tag phase, after the world

    private class NoDepthSubmit(
        val pose: PoseStack.Pose,
        val renderType: RenderType,
        val renderer: SubmitNodeCollector.CustomGeometryRenderer,
    ) : TranslucentSubmit {
        override fun distanceToCameraSq(): Float = Float.MAX_VALUE
        override fun featureType(): FeatureRendererType<NoDepthSubmit> = NoDepthFeatureRenderer.TYPE
    }

    private class NoDepthFeatureRenderer : RenderTypeFeatureRenderer<NoDepthSubmit>() {
        override fun buildGroup(context: FeatureFrameContext, submits: List<NoDepthSubmit>) {
            for (submit in submits) submit.renderer.render(submit.pose, getVertexBuilder(submit.renderType))
        }

        companion object {
            val TYPE: FeatureRendererType<NoDepthSubmit> = FeatureRendererType.create("skyfart_see_through")
        }
    }
}
