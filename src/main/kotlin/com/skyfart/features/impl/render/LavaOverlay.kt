package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.color.block.BlockTintSource
import net.minecraft.client.color.block.BlockTintSources
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.client.renderer.block.FluidModel
import net.minecraft.client.renderer.block.FluidStateModelSet
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids

/**
 * Draws lava with the water texture (client-side only), optionally tinted with your own color and made more
 * see-through. Named "Lava to Water" before; saved settings carry over.
 *
 * Ported from LayBalt-QOL's LavaToWater (The Unlicense): lava's fluid model is swapped for water's in
 * `FluidStateModelSet.get`, and chunks are rebuilt when the look changes. Hook: `FluidStateModelSetMixin`.
 * The opacity is SkyFart's: it scales the alpha of the tint, which both vanilla and Sodium put on every vertex.
 */
object LavaOverlay : Module(
    name = "Lava Overlay",
    category = Category.RENDER,
    description = "Draws lava with the water texture, in your own color and opacity.",
) {
    override val legacyNames: List<String> get() = listOf("Lava to Water")

    private val tint by BooleanSetting("Color Tint", false, desc = "Tints the water look with your own color instead of the biome's water color.")
    private val tintColor by ColorSetting("Tint Color", Color(63, 118, 228, 1f), desc = "Color of the lava.")
        .withDependency { tint }
    private val opacity by NumberSetting("Lava Opacity", 100, 0..100, 1, desc = "100% looks like water, lower is more see-through, 0% is fully clear. Clear lava still burns.", unit = "%")

    /** What the chunks were last built with. Read by the chunk builder threads, replaced as a whole. */
    private data class Look(val tint: Int?, val alpha: Int)

    @Volatile private var look: Look? = null

    private const val SETTLE_TICKS = 4
    private var pending: Look? = null
    private var settled = 0

    private class Built(val look: Look, val water: FluidModel, val model: FluidModel)

    @Volatile private var built: Built? = null

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            // Rebuild the chunks whenever what lava looks like changes.
            val wanted = if (!enabled) null else Look(if (tint) tintColor.rgba and 0xFFFFFF else null, alpha())
            // Wait for the value to settle: a rebuild per slider step would stall the game.
            settled = if (wanted == pending) settled + 1 else 0
            pending = wanted
            if (wanted != look && settled >= SETTLE_TICKS) {
                look = wanted
                if (mc.level != null) mc.levelExtractor.allChanged()
            }
        }
    }

    /** Never 0: Sodium draws a tint with no alpha at all as opaque. 1 of 255 is invisible. */
    private fun alpha(): Int = (opacity * 255 / 100).coerceIn(1, 255)

    @JvmStatic
    fun model(set: FluidStateModelSet, state: FluidState): FluidModel? {
        val look = look ?: return null
        if (state.type != Fluids.LAVA && state.type != Fluids.FLOWING_LAVA) return null
        val water = set.get(Fluids.WATER.defaultFluidState())
        if (look.tint == null && look.alpha == 255) return water
        built?.takeIf { it.look == look && it.water === water }?.let { return it.model }

        val alphaBits = look.alpha shl 24
        val biomeTint = water.tintSource()
        val source = when {
            look.tint != null -> BlockTintSources.constant(alphaBits or look.tint)
            biomeTint != null -> Faded(biomeTint, alphaBits)
            else -> BlockTintSources.constant(alphaBits or 0xFFFFFF)
        }
        return FluidModel(water.layer(), water.stillMaterial(), water.flowingMaterial(), water.overlayMaterial(), source)
            .also { built = Built(look, water, it) }
    }

    /** The biome's water color with another alpha. */
    private class Faded(private val source: BlockTintSource, private val alphaBits: Int) : BlockTintSource {
        override fun color(state: BlockState): Int = fade(source.color(state))

        override fun colorInWorld(state: BlockState, level: BlockAndTintGetter, pos: BlockPos): Int = fade(source.colorInWorld(state, level, pos))

        private fun fade(color: Int): Int = (color and 0xFFFFFF) or alphaBits
    }
}
