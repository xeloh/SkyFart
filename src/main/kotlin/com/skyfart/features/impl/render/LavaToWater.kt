package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.color.block.BlockTintSources
import net.minecraft.client.renderer.block.FluidModel
import net.minecraft.client.renderer.block.FluidStateModelSet
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids

/**
 * Draws lava with the water texture (client-side only), optionally tinted with your own color.
 *
 * Ported from LayBalt-QOL's LavaToWater (The Unlicense): lava's fluid model is swapped for water's in
 * `FluidStateModelSet.get`, and chunks are rebuilt when the look changes. Hook: `FluidStateModelSetMixin`.
 */
object LavaToWater : Module(
    name = "Lava to Water",
    category = Category.RENDER,
    description = "Draws lava with the water texture.",
) {
    private val tint by BooleanSetting("Color Tint", false, desc = "Tints the water look with your own color instead of the biome's water color.")
    private val tintColor by ColorSetting("Tint Color", Color(63, 118, 228, 1f), desc = "Color of the lava-water.")
        .withDependency { tint }

    private var appliedKey = 0L
    private var tinted: FluidModel? = null
    private var tintedFor = 0

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            // Rebuild the chunks whenever what lava looks like changes.
            val key = if (!enabled) 0L else if (!tint) 1L else (2L shl 32) or (tintColor.rgba.toLong() and 0xFFFFFFFFL)
            if (key != appliedKey) {
                appliedKey = key
                if (mc.level != null) mc.levelExtractor.allChanged()
            }
        }
    }

    @JvmStatic
    fun model(set: FluidStateModelSet, state: FluidState): FluidModel? {
        if (!enabled) return null
        if (state.type != Fluids.LAVA && state.type != Fluids.FLOWING_LAVA) return null
        val water = set.get(Fluids.WATER.defaultFluidState())
        if (!tint) return water
        val rgb = tintColor.rgba and 0xFFFFFF
        tinted?.takeIf { tintedFor == rgb }?.let { return it }
        return FluidModel(water.layer(), water.stillMaterial(), water.flowingMaterial(), water.overlayMaterial(), BlockTintSources.constant(rgb, rgb))
            .also { tinted = it; tintedFor = rgb }
    }
}
