package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.CameraType
import net.minecraft.core.Holder
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity

/**
 * Everything about the camera and what covers it, in one module (it was *Custom FOV* and *Overlay Tweaks*).
 *
 * - Front camera: `MinecraftMixin` (the perspective key)
 * - FOV: `CameraMixin`. Sprinting, speed and bows still change it as set by vanilla's FOV Effects option, and dying
 *   and being under water as in vanilla.
 * - Fire and water overlays: `ScreenEffectRendererMixin`; portal overlay: `HudMixin`
 * - Nausea: `LivingEntityMixin` (the strength the screen warp and the nausea texture are drawn with)
 * - Blindness and Darkness: `MobEffectFogEnvironmentMixin` (fog), `CameraMixin` (hidden sky) and `LivingEntityMixin`
 *   (the darkening pulse)
 */
object CameraUtils : Module(
    name = "Camera Utils",
    category = Category.RENDER,
    description = "Custom FOV, no front camera, and no fire, water, nausea, blindness or portal effects over your view.",
) {
    override val legacyNames get() = listOf("Overlay Tweaks", "Custom FOV")
    override val legacySwitches get() = mapOf("Custom FOV" to "Custom FOV")
    override val legacySettings get() = mapOf(
        "Hide Fire Overlay" to "Remove Fire Overlay",
        "Hide Water Overlay" to "Remove Water Overlay",
        "Remove Nausea" to "Remove Nausea Effect",
    )

    private const val MAX_RESULT = 175f

    private val noFrontCamera by BooleanSetting("Disable Front Camera", false, desc = "The perspective key (F5) only switches between first person and third person from behind.")
    private val customFov by BooleanSetting("Custom FOV", false, desc = "Uses the field of view below instead of the one in the video settings.")
    private val fov by NumberSetting("FOV", 110, 30..170, desc = "Field of view in degrees.").withDependency { customFov }
    private val noFire by BooleanSetting("Remove Fire Overlay", true, desc = "Hides the flames in front of the camera while you are burning.")
    private val noWater by BooleanSetting("Remove Water Overlay", true, desc = "Hides the underwater texture over the screen.")
    private val noNausea by BooleanSetting("Remove Nausea Effect", true, desc = "Removes the screen warping and texture of nausea.")
    private val noBlindness by BooleanSetting("Remove Blindness", false, desc = "Removes the black fog and darkening of the Blindness and Darkness effects.")
    private val noPortal by BooleanSetting("Remove Portal Overlay", false, desc = "Hides the swirling Nether portal texture over the screen.")

    /** Overlays skipped and the last FOV used, for the self-test. */
    var hiddenFire = 0
        private set
    var hiddenWater = 0
        private set
    var lastFov = 0f
        private set

    /** The perspective to switch to, where vanilla would switch to [next]. */
    @JvmStatic
    fun nextPerspective(next: CameraType): CameraType =
        if (enabled && noFrontCamera && next == CameraType.THIRD_PERSON_FRONT) CameraType.FIRST_PERSON else next

    /** The base FOV: replaces the video setting. */
    @JvmStatic
    fun baseFov(vanilla: Int): Int = if (enabled && customFov) fov else vanilla

    /** The final FOV, kept below 180 degrees where the projection breaks. */
    @JvmStatic
    fun result(fov: Float): Float {
        if (!enabled || !customFov) return fov
        return fov.coerceAtMost(MAX_RESULT).also { lastFov = it }
    }

    @JvmStatic
    fun hideFire(): Boolean = (enabled && noFire).also { if (it) hiddenFire++ }

    @JvmStatic
    fun hideWater(): Boolean = (enabled && noWater).also { if (it) hiddenWater++ }

    @JvmStatic
    fun hidePortal(): Boolean = enabled && noPortal

    /** Whether the fog and dark sky of Blindness and Darkness are left out. */
    @JvmStatic
    fun hideBlindness(): Boolean = enabled && noBlindness

    /** The strength [effect] is drawn with for [entity]: 0 for yourself when its visuals are removed. */
    @JvmStatic
    fun effectBlend(entity: LivingEntity, effect: Holder<MobEffect>, value: Float): Float {
        if (value == 0f || !enabled || entity !== mc.player) return value
        val removed = (noNausea && effect == MobEffects.NAUSEA) || (noBlindness && effect == MobEffects.DARKNESS)
        return if (removed) 0f else value
    }
}
