package com.skyfart.clickgui.ui.components

import com.skyfart.utils.render.keepPose
import androidx.compose.runtime.Composable
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.utils.render.roundedTexture
import com.skyfart.ui.compose.Canvas
import com.skyfart.ui.compose.UiNode
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.size
import net.minecraft.resources.Identifier

@Composable
fun Icon(
    texture: Identifier,
    size: Int,
    hovered: (() -> Boolean)? = null,
    rotation: () -> Float = { 0f },
    onClick: (() -> Unit)? = null
): UiNode {
    val hover = rememberHover(hovered = hovered)
    return Canvas { graphics ->
        graphics.keepPose {
            graphics.pose().translate(x + size / 2f, y + size / 2f)
            graphics.pose().scale(1f + 0.15f * hover.value)
            graphics.pose().rotate(rotation())
            graphics.pose().translate(-size / 2f, -size / 2f)
            graphics.roundedTexture(0, 0, size, size, texture)
        }
    }.clickable(onClick = onClick).size(size).hoverable(hover)
}