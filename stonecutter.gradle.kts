plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") apply false
    kotlin("jvm") apply false
    kotlin("plugin.compose") apply false
}

stonecutter active "26.3"

stonecutter parameters {
    // Sources in src/ are written against 26.3. 26.3 moved the GPU API from com.mojang.blaze3d
    // to com.mojang.renderpearl.api; these swaps rewrite the imports when building 26.2.
    replacements {
        string(current.parsed >= "26.3") {
            replace("import com.mojang.blaze3d.GpuFormat", "import com.mojang.renderpearl.api.GpuFormat")
            replace("import com.mojang.blaze3d.pipeline.RenderPipeline", "import com.mojang.renderpearl.api.pipeline.RenderPipeline")
            replace("import com.mojang.blaze3d.textures.FilterMode", "import com.mojang.renderpearl.api.textures.FilterMode")
            replace("import com.mojang.blaze3d.vertex.VertexFormat", "import com.mojang.renderpearl.api.vertex.VertexFormat")
            replace("import com.mojang.blaze3d.pipeline.BlendFunction", "import com.mojang.renderpearl.api.pipeline.BlendFunction")
            replace("import com.mojang.blaze3d.pipeline.ColorTargetState", "import com.mojang.renderpearl.api.pipeline.ColorTargetState")
            replace("import com.mojang.blaze3d.pipeline.DepthStencilState", "import com.mojang.renderpearl.api.pipeline.DepthStencilState")
            // Mixin descriptors that name the pipeline class.
            replace("Lcom/mojang/blaze3d/pipeline/RenderPipeline;", "Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;")
        }
    }
}
