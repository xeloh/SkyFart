package com.skyfart.clickgui.settings.impl

import com.skyfart.SkyFart
import androidx.compose.runtime.Composable
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.animateProgress
import com.skyfart.clickgui.ui.components.Icon
import com.skyfart.ui.Easing
import net.minecraft.resources.Identifier
import kotlin.math.PI

/**
 * A setting intended to show or hide other settings in the GUI.
 *
 * @author Bonsai
 */
class DropdownSetting(
    name: String,
    override val default: Boolean = false,
    desc: String
) : RenderableSetting<Boolean>(name, desc) {

    override var value: Boolean = default
    private var enabled: Boolean by this::value

    @Composable
    override fun Content() {
        SettingRow { hovered ->
            val turn = animateProgress(200, Easing.EASE_IN_OUT) { enabled }
            Icon(CHEVRON, CHEVRON_SIZE, hovered = hovered, rotation = { turn.value * QUARTER_TURN }, onClick = { enabled = !enabled })
        }
    }

    private companion object {
        val CHEVRON: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "textures/chevron.png")
        const val QUARTER_TURN = (PI / 2).toFloat()
        const val CHEVRON_SIZE = 15
    }
}