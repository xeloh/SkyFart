package com.skyfart.features.impl.overlay

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.core.Holder
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity

/**
 * Removes full-screen overlays: the first-person fire overlay while burning, the underwater texture and the nausea
 * distortion (both the screen warp and the nausea texture). Hooks: `ScreenEffectRendererMixin`, `LivingEntityMixin`.
 */
object OverlayTweaks : Module(
    name = "Overlay Tweaks",
    category = Category.OVERLAY,
    description = "Hides the fire and underwater screen overlays and the nausea distortion.",
) {
    private val hideFire by BooleanSetting("Hide Fire Overlay", true, desc = "Hides the flames in front of the camera while you are burning.")
    private val hideWater by BooleanSetting("Hide Water Overlay", true, desc = "Hides the underwater texture over the screen.")
    private val removeNausea by BooleanSetting("Remove Nausea", true, desc = "Removes the screen warping and texture of nausea.")

    /** Overlays skipped, for the self-test. */
    var hiddenFire = 0
        private set
    var hiddenWater = 0
        private set

    @JvmStatic
    fun hideFire(): Boolean = (enabled && hideFire).also { if (it) hiddenFire++ }

    @JvmStatic
    fun hideWater(): Boolean = (enabled && hideWater).also { if (it) hiddenWater++ }

    /** The nausea strength the client uses for [entity]: 0 for yourself while nausea is removed. */
    @JvmStatic
    fun effectBlend(entity: LivingEntity, effect: Holder<MobEffect>, value: Float): Float {
        if (value == 0f || !enabled || !removeNausea || effect != MobEffects.NAUSEA) return value
        return if (entity === mc.player) 0f else value
    }
}
