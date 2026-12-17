package com.skyfart.clickgui

import androidx.compose.runtime.staticCompositionLocalOf
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.Color
import com.skyfart.utils.Color.Companion.brighter
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import net.minecraft.util.ARGB

/**
 * Layout constants and colours of the ClickGUI.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking). Layout is unchanged; the colourway
 * is grey and white: charcoal panels, medium-grey surfaces and a white accent (configurable).
 */
object GuiTheme {

    /** Width of a ClickGUI row, and of a setting unless [LocalRowWidth] says otherwise. */
    const val ROW_WIDTH = 160
    const val ROW_HEIGHT = 21
    const val RADIUS = 5f
    const val CAP = 5
    const val PADDING = 6
    const val INNER_WIDTH = ROW_WIDTH - PADDING * 2

    const val PANEL_BLUR = 12f

    val CORNERS = Corners(RADIUS)

    /** Panel and row background (dark charcoal). */
    val background: Color get() = Colors.gray26

    /** Controls drawn on top of the background (medium charcoal). */
    val surface: Color get() = Colors.gray38

    /** Accent for active toggles, outlines, sliders and highlights (white by default). */
    val accent: Color get() = ClickGUIModule.clickGUIColor

    /**
     * Strict dark mode: an enabled module row is only lifted slightly from [background] (never filled with
     * the accent), and marked with an accent bar on its left edge and white text.
     */
    val enabledRow: Color = Color(46, 46, 46)

    /** Label colour of a disabled module row; enabled rows use white. */
    val disabledText: Color = Color(170, 170, 170)

    /** Width of the accent bar on the left of an enabled module row. */
    const val ACCENT_BAR = 2

    /** Fill of an active switch: the accent dimmed to silver, so the white knob stays visible. */
    val switchFill: Color get() = Color(accent.hue, accent.saturation, accent.brightness * 0.68f, accent.alphaFloat)

    val shadow: Color = Color(0, 0, 0, 0.4f)
}

/** Width of the settings inside: [GuiTheme.ROW_WIDTH] in the ClickGUI, wider in the cards of [ModuleMenuScreen]. */
val LocalRowWidth = staticCompositionLocalOf { GuiTheme.ROW_WIDTH }

fun blend(from: Int, to: Int, progress: Float): Int = ARGB.srgbLerp(progress, from, to)
fun Color.hoverTint(hover: Float, factor: Float = 1.3f): Int =
    if (hover <= 0f) rgba else blend(rgba, brighter(factor).rgba, hover)
