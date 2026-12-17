package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.Composable
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.size
import com.skyfart.utils.Colors

/**
 * A section title with a divider line inside a module's dropdown, grouping the settings that follow it. Holds no
 * value and is never saved. Its [name] must be unique within the module, so [title] is what is shown.
 */
class SectionSetting(name: String, private val title: String = name) : RenderableSetting<Unit>(name, "") {

    override val default: Unit = Unit
    override var value: Unit = Unit

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        Box().size(rowWidth, HEIGHT).drawBehind { graphics ->
            graphics.fill(x + GuiTheme.PADDING, bottom - 2, right - GuiTheme.PADDING, bottom - 1, GuiTheme.surface.rgba)
            graphics.textMiddle("§l$title", x + GuiTheme.PADDING, y + 2, bottom - 2, Colors.WHITE.rgba)
        }
    }

    private companion object {
        const val HEIGHT = 18
    }
}
