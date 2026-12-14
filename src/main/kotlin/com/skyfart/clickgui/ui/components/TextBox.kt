package com.skyfart.clickgui.ui.components

import androidx.compose.runtime.*
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.utils.Colors
import com.skyfart.ui.compose.FocusRequester
import com.skyfart.ui.compose.TextInput
import com.skyfart.ui.compose.UiNode
import com.skyfart.ui.compose.drawBehind

@Composable
fun TextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    maxLength: Int = 32,
    centered: Boolean = false,
    radius: Float = GuiTheme.RADIUS,
    filter: (String) -> String = { it },
    focusRequester: FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {},
): UiNode {
    var focused by remember { mutableStateOf(false) }
    return TextInput(
        value, onValueChange, maxLength, centered, filter, focusRequester,
        onFocusChanged = {
            focused = it
            onFocusChanged(it)
        },
    ).outlined(radius).drawBehind { graphics ->
        if (value.isNotEmpty() || focused || placeholder.isEmpty()) return@drawBehind
        val textX = if (centered) x + width / 2 - mc.font.width(placeholder) / 2 else x + 4
        graphics.textMiddle(placeholder, textX, y, bottom, Colors.MINECRAFT_GRAY.rgba)
    }
}