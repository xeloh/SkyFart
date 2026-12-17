package com.skyfart.features.impl.hud

import com.skyfart.utils.render.keepPose
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.roundToInt

/**
 * Draws a configurable crosshair in place of the vanilla one. Vanilla still decides when a crosshair is shown
 * (first person, not hidden, spectator rules) and still draws the attack indicator; only the cross is replaced
 * (`HudMixin`).
 */
object CustomCrosshair : Module(
    name = "Custom Crosshair",
    category = Category.HUD,
    description = "Replaces the vanilla crosshair with a configurable one. Edited in /sf crosshair.",
) {
    override val inClickGui: Boolean get() = false // its own menu

    enum class CrosshairColor { WHITE, GREY, CUSTOM }

    private val length by NumberSetting("Size", 4, 0..20, desc = "Length of each arm, in GUI pixels.")
    private val thickness by NumberSetting("Thickness", 1, 1..5, desc = "Width of each arm, in GUI pixels.")
    private val gap by NumberSetting("Gap", 2, 0..10, desc = "Space between the center and each arm.")
    private val centerDot by BooleanSetting("Center Dot", false, desc = "Draws a dot in the middle.")
    private val outline by BooleanSetting("Outline", true, desc = "Draws a thin dark outline around every part.")
    private val colorMode by SelectorSetting("Color", CrosshairColor.WHITE, desc = "White, grey or a color of your own.")
    private val customColor by ColorSetting("Custom Color", Color(255, 255, 255), allowAlpha = true, desc = "Used when Color is Custom.")
        .withDependency { colorMode == CrosshairColor.CUSTOM }

    private val outlineColor = Color(0, 0, 0, 0.6f)
    private val grey = Color(170, 170, 170)
    private val white = Color(255, 255, 255)

    /** Frames drawn, for the self-test. */
    var drawnFrames = 0
        private set

    /** Draws the crosshair at the center of the screen. */
    @JvmStatic
    fun draw(graphics: GuiGraphicsExtractor) {
        drawnFrames++
        drawAt(graphics, graphics.guiWidth() / 2, graphics.guiHeight() / 2)
    }

    /**
     * Draws the crosshair around ([centerX], [centerY]) in the pixels it has in game: one crosshair pixel is one GUI
     * pixel at the current GUI scale, on whole screen pixels, whatever scale the calling menu draws at.
     */
    fun drawPreview(graphics: GuiGraphicsExtractor, centerX: Int, centerY: Int) {
        val pose = graphics.pose()
        val pixels = SkyFart.mc.window.guiScale.toFloat()
        fun snap(gui: Float): Float = (gui * pixels).roundToInt() / pixels
        val x = snap(pose.m00() * centerX + pose.m20())
        val y = snap(pose.m11() * centerY + pose.m21())
        graphics.keepPose {
            pose.identity()
            pose.translate(x, y)
            drawAt(graphics, 0, 0)
        }
    }

    /** Setting names, in the order the `/sf crosshair` menu shows them. */
    val MENU_SETTINGS = listOf("Size", "Thickness", "Gap", "Center Dot", "Outline", "Color", "Custom Color")

    private fun drawAt(graphics: GuiGraphicsExtractor, centerX: Int, centerY: Int) {
        val color = when (colorMode) {
            CrosshairColor.WHITE -> white
            CrosshairColor.GREY -> grey
            CrosshairColor.CUSTOM -> customColor
        }
        val cx = 0
        val cy = 0
        val t = thickness
        val half = t / 2
        val parts = ArrayList<IntArray>(5)
        if (length > 0) {
            parts += intArrayOf(cx - gap - length, cy - half, cx - gap, cy - half + t) // left
            parts += intArrayOf(cx + gap + (t and 1), cy - half, cx + gap + (t and 1) + length, cy - half + t) // right
            parts += intArrayOf(cx - half, cy - gap - length, cx - half + t, cy - gap) // top
            parts += intArrayOf(cx - half, cy + gap + (t and 1), cx - half + t, cy + gap + (t and 1) + length) // bottom
        }
        if (centerDot) parts += intArrayOf(cx - half, cy - half, cx - half + t, cy - half + t)
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int, rgba: Int) =
            graphics.fill(centerX + x0, centerY + y0, centerX + x1, centerY + y1, rgba)
        if (outline) for (p in parts) fill(p[0] - 1, p[1] - 1, p[2] + 1, p[3] + 1, outlineColor.rgba)
        for (p in parts) fill(p[0], p[1], p[2], p[3], color.rgba)
    }
}
