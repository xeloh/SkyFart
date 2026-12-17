package com.skyfart.utils.render

import com.skyfart.SkyFart.mc
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.FormattedCharSequence
import org.joml.Matrix3x2f
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot

fun GuiGraphicsExtractor.text(text: String, x: Int, y: Int, color: Color = Colors.WHITE, shadow: Boolean = true) {
    text(mc.font, text, x, y, color.rgba, shadow)
}

fun GuiGraphicsExtractor.text(text: FormattedCharSequence, x: Int, y: Int, color: Color = Colors.WHITE, shadow: Boolean = true) {
    text(mc.font, text, x, y, color.rgba, shadow)
}

fun GuiGraphicsExtractor.textDim(text: String, x: Int, y: Int, color: Color = Colors.WHITE, shadow: Boolean = true): Pair<Int, Int> {
    text(text, x, y, color, shadow)
    return mc.font.width(text) to mc.font.lineHeight
}

fun GuiGraphicsExtractor.textDim(text: FormattedCharSequence, x: Int, y: Int, color: Color = Colors.WHITE, shadow: Boolean = true): Pair<Int, Int> {
    text(text, x, y, color, shadow)
    return mc.font.width(text) to mc.font.lineHeight
}

fun getStringWidth(text: String): Int = mc.font.width(text)

fun GuiGraphicsExtractor.hollowFill(x: Int, y: Int, width: Int, height: Int, thickness: Int, color: Color) {
    fill(x, y, x + width, y + thickness, color.rgba)
    fill(x, y + height - thickness, x + width, y + height, color.rgba)
    fill(x, y + thickness, x + thickness, y + height - thickness, color.rgba)
    fill(x + width - thickness, y + thickness, x + width, y + height - thickness, color.rgba)
}

/**
 * Runs [block], which may move, rotate and scale the pose, and puts the pose back afterwards, also when it throws.
 *
 * The pose is restored from a copy instead of `pushMatrix`/`popMatrix`: Minecraft's GUI matrix stack is only 16 deep,
 * which nested menus run out of, and a missed pop would leak a level.
 */
inline fun <T> GuiGraphicsExtractor.keepPose(block: () -> T): T {
    val pose = pose()
    val m00 = pose.m00()
    val m01 = pose.m01()
    val m10 = pose.m10()
    val m11 = pose.m11()
    val m20 = pose.m20()
    val m21 = pose.m21()
    try {
        return block()
    } finally {
        pose.set(m00, m01, m10, m11, m20, m21)
    }
}

fun GuiGraphicsExtractor.drawLine(
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    color: Color,
    lineWidth: Float = 1f
) {
    val dx = x2 - x1
    val dy = y2 - y1
    val length = hypot(dx, dy)

    keepPose {
        pose().translate(x1, y1)
        pose().mul(Matrix3x2f().identity().rotate(atan2(dy, dx)))
        pose().scale(1f, lineWidth)

        fill(0, -1, ceil(length).toInt(), 1, color.rgba)

    }
}