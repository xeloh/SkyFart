package com.skyfart.features.impl.audio

import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage

/** Test module for action buttons. */
object TestActions : Module(
    name = "Test Actions",
    category = Category.AUDIO_MISC,
    description = "Buttons for testing the ClickGUI.",
) {
    private val hello by ActionSetting("Say Hello", desc = "Prints a message in chat.") { modMessage("Hello from SkyFart!") }
    private val resetPanels by ActionSetting("Reset Panels", desc = "Moves the ClickGUI panels back to their default positions.") { ClickGUIModule.resetPositions() }
}
