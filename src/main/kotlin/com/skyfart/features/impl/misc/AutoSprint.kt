package com.skyfart.features.impl.misc

import com.skyfart.dev.PacketMonitor
import com.skyfart.features.Category
import com.skyfart.features.Module

/**
 * Sprints whenever you move forward, as if the sprint key were held (`KeyboardInputMixin`). Vanilla rules still
 * apply: no sprinting while sneaking, using an item, blind or out of food. Toggle it with its Keybind setting.
 */
object AutoSprint : Module(
    name = "Auto Sprint",
    category = Category.MISC,
    description = "Sprints automatically whenever you move forward.",
) {
    /** True if the sprint key should count as held this tick. */
    @JvmStatic
    fun holdSprint(vanilla: Boolean, forward: Boolean): Boolean = vanilla || (enabled && forward && !PacketMonitor.maskKey(name, "Sprint"))
}
