package com.skyfart.features.impl.misc

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.KeyMappingAccessor
import com.skyfart.utils.HeldKeys
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.minecraft.client.KeyMapping

/**
 * A second key each for attack/destroy and jump, for farming. They only do something while you physically hold them:
 * one press is one click, and letting go ends it at once. Nothing is held or repeated for the player, and the game's
 * own key binds are not changed.
 *
 * Hooks: `MinecraftMixin` (attack), `KeyboardInputMixin` (jump). Written for SkyFart.
 */
object FarmKeys : Module(
    name = "Farm Keys Toggler",
    category = Category.MISC,
    description = "Extra keys for breaking blocks and jumping, which work only while you hold them down. Minecraft's own key binds keep working.",
) {
    private val attackKey: KeybindSetting = +KeybindSetting("Attack / Destroy Key", InputConstants.UNKNOWN, "A second key for Attack/Destroy. Works only while you hold it down.")
        .onPress { pressAttack() }
    private val jumpKey = +KeybindSetting("Jump Key", InputConstants.UNKNOWN, "A second key for Jump. Works only while you hold it down.")
    private val onlyInGarden by BooleanSetting("Only In Garden", true, desc = "The keys only work in the SkyBlock Garden.")

    private val active: Boolean get() = enabled && mc.gui.screen() == null && (!onlyInGarden || SkyBlockLocation.inGarden)

    /** The click that comes with a press, as with the real key. Repeats the system sends for a held key do not count. */
    private fun pressAttack() {
        val mapping = mc.options.keyAttack
        if (HeldKeys.repeated || mapping.matches(attackKey.boundKey) || !active) return
        val clicks = mapping as KeyMappingAccessor
        clicks.setSkyfartClickCount(clicks.skyfartClickCount + 1)
    }

    @JvmStatic
    fun holdsAttack(mapping: KeyMapping): Boolean = mapping === mc.options.keyAttack && active && HeldKeys.isDown(attackKey.boundKey)

    @JvmStatic
    fun holdsJump(mapping: KeyMapping): Boolean = mapping === mc.options.keyJump && active && HeldKeys.isDown(jumpKey.boundKey)
}
