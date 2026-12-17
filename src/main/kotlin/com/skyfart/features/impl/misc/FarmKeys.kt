package com.skyfart.features.impl.misc

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.dev.PacketMonitor
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.KeyMappingAccessor
import com.skyfart.utils.HeldKeys
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.KeyMapping

/**
 * Puts attack/destroy and jump on other keys while farming. The keys only do something while you physically hold them:
 * one press is one click, and letting go ends it at once. Nothing is held or repeated for the player.
 *
 * While the keys are active, whatever Minecraft has bound to them does nothing ([overrides]): with attack on Space,
 * Space does not jump. Minecraft's key binds themselves are never changed, so they are back as soon as the module is
 * off, a screen is open or you leave the Garden.
 *
 * Hooks: `KeyMappingMixin` (the key's normal action), `MinecraftMixin` (attack), `KeyboardInputMixin` (jump). Written
 * for SkyFart.
 */
object FarmKeys : Module(
    name = "Farm Keys Toggler",
    category = Category.MISC,
    description = "Puts breaking blocks and jumping on other keys, which work only while you hold them. Their normal action is off meanwhile.",
) {
    private val attackKey: KeybindSetting = +KeybindSetting("Attack / Destroy Key", InputConstants.UNKNOWN, "Attack/Destroy while you hold it down. What Minecraft normally does with this key is off meanwhile.")
        .onPress { pressAttack() }
    private val jumpKey = +KeybindSetting("Jump Key", InputConstants.UNKNOWN, "Jump while you hold it down. What Minecraft normally does with this key is off meanwhile.")
    private val onlyInGarden by BooleanSetting("Only In Garden", true, desc = "The keys only work in the SkyBlock Garden.")

    private val active: Boolean get() = enabled && mc.gui.screen() == null && (!onlyInGarden || SkyBlockLocation.inGarden)

    private var wasActive = false

    init {
        // A key already held when the override starts (or pressed again by Minecraft as a screen closes) still has its
        // normal action held down. Runs before the tick reads the keys.
        ClientTickEvents.START_CLIENT_TICK.register {
            val active = active
            if (active && !wasActive) {
                mc.options.keyMappings.forEach { if (it.matches(attackKey.boundKey) || it.matches(jumpKey.boundKey)) it.setDown(false) }
            }
            wasActive = active
        }
    }

    /** Whether [key] is one of the two keys and active, so that presses must not reach Minecraft's own key binds. */
    @JvmStatic
    fun overrides(key: InputConstants.Key): Boolean =
        key != InputConstants.UNKNOWN && (key == attackKey.boundKey || key == jumpKey.boundKey) && active

    /** The click that comes with a press, as with the real key. Repeats the system sends for a held key do not count. */
    private fun pressAttack() {
        if (HeldKeys.repeated || !active || PacketMonitor.maskKey(name, "Attack")) return
        val clicks = mc.options.keyAttack as KeyMappingAccessor
        clicks.setSkyfartClickCount(clicks.skyfartClickCount + 1)
    }

    @JvmStatic
    fun holdsAttack(mapping: KeyMapping): Boolean = mapping === mc.options.keyAttack && active && HeldKeys.isDown(attackKey.boundKey) && !PacketMonitor.maskKey(name, "Attack")

    @JvmStatic
    fun holdsJump(mapping: KeyMapping): Boolean = mapping === mc.options.keyJump && active && HeldKeys.isDown(jumpKey.boundKey) && !PacketMonitor.maskKey(name, "Jump")
}
