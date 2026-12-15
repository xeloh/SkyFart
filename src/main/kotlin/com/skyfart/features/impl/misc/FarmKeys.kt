package com.skyfart.features.impl.misc

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.KeyMapping
import net.minecraft.client.multiplayer.ClientLevel

/**
 * Counts the attack and jump keys as held, and stops the mouse from turning the camera, while the module is on. The
 * key mappings themselves are never changed, so nothing can stay stuck: turning the module off is all it takes.
 *
 * It turns itself off when a screen opens, the world changes or you disconnect. Turned on in the ClickGUI, it starts
 * once the menu is closed.
 *
 * Hooks: `MinecraftMixin` (attack), `KeyboardInputMixin` (jump), `MouseHandlerMixin` (camera; the hook point is the
 * one of LayBalt-QOL's and OdinClient's Farm Keys, see THIRD_PARTY_NOTICES.md). The code is SkyFart's own.
 */
object FarmKeys : Module(
    name = "Farm Keys Toggler",
    category = Category.MISC,
    description = "Holds the break and jump keys for you and locks the camera, for farming. Set a Keybind to switch it. Turns itself off when a menu opens or you change worlds.",
) {
    private val holdAttack by BooleanSetting("Break Key Overrider", true, desc = "Block Breaking Key Overrider: holds down your Attack/Destroy key while Farm Keys Toggler is on.")
    private val holdJump by BooleanSetting("Jump Key Overrider", false, desc = "Holds down your Jump key while Farm Keys Toggler is on.")
    private val lockCamera by BooleanSetting("Camera Lock", true, desc = "Mouse movement does not turn the camera while Farm Keys Toggler is on. The cursor in menus is not affected.")

    /** The world the keys are being held in; null until the first tick without a screen after turning on. */
    private var level: ClientLevel? = null

    private val active: Boolean get() = enabled && level != null && level === mc.level && mc.gui.screen() == null

    init {
        ClientTickEvents.END_CLIENT_TICK.register { if (enabled) tick() }
    }

    override fun onEnable() {
        level = null
    }

    override fun onDisable() {
        level = null
    }

    private fun tick() {
        val current = mc.level
        val started = level
        when {
            // Also when the game starts with the module saved as on.
            current == null -> stop(null)
            started == null -> if (mc.gui.screen() == null) level = current
            started !== current -> stop("you changed worlds")
            mc.gui.screen() != null -> stop("a menu was opened")
        }
    }

    private fun stop(reason: String?) {
        toggle()
        config?.save()
        if (reason != null && ClickGUIModule.enableNotification) modMessage("$name §7disabled, $reason.")
    }

    @JvmStatic
    fun holdsAttack(mapping: KeyMapping): Boolean = active && holdAttack && mapping === mc.options.keyAttack

    @JvmStatic
    fun holdsJump(mapping: KeyMapping): Boolean = active && holdJump && mapping === mc.options.keyJump

    @JvmStatic
    val cameraLocked: Boolean get() = active && lockCamera
}
