package com.skyfart.utils.render

import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.skyfart.SkyFart
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier

/**
 * GUI pipelines for the SDF rounded-rectangle renderer.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking): only the GUI pipelines are kept.
 */
object CustomRenderPipelines {

    val PIPELINE_ROUND_RECT: RenderPipeline = roundRect("round_rect", RenderPipelines.GUI_SNIPPET)
    val PIPELINE_ROUND_RECT_TEXTURED: RenderPipeline = roundRect("round_rect_textured", RenderPipelines.GUI_TEXTURED_SNIPPET)
    val PIPELINE_ROUND_RECT_SHADOW: RenderPipeline = roundRect("round_rect_shadow", RenderPipelines.GUI_SNIPPET)

    /** Forces the pipelines to register during client init. */
    fun init() = Unit

    private fun roundRect(name: String, snippet: RenderPipeline.Snippet): RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(snippet)
            .withLocation(Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "pipeline/$name"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "core/$name"))
            .withVertexShader(Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "core/round_rect"))
            .withVertexBinding(0, RoundedRectRenderer.FORMAT)
            .build()
    )
}
