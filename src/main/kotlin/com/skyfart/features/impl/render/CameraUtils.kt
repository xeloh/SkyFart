package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.CameraType
import net.minecraft.core.Holder
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity

/**
 * Everything about the camera and what covers it, in one module (it was *Overlay Tweaks*).
 *
 * - Front camera: `MinecraftMixin` (the perspective key)
 * - Fire and water overlays: `ScreenEffectRendererMixin`; portal overlay: `HudMixin`
 * - Lava fog: `FogRendererMixin`
 * - Loading terrain screen: `ClientPacketListenerMixin`
 * - Nausea: `LivingEntityMixin` (the strength the screen warp and the nausea texture are drawn with)
 */
object CameraUtils : Module(
    name = "Camera Utils",
    category = Category.RENDER,
    description = "No front camera, and no fire, water, lava, nausea or portal effects over your view.",
) {
    override val legacyNames get() = listOf("Overlay Tweaks")
    override val legacySettings get() = mapOf(
        "Hide Fire Overlay" to "Remove Fire Overlay",
        "Hide Water Overlay" to "Remove Water Overlay",
        "Remove Nausea" to "Remove Nausea Effect",
    )

    private val noFrontCamera by BooleanSetting("Disable Front Camera", false, desc = "The perspective key (F5) only switches between first person and third person from behind.")
    private val noFire by BooleanSetting("Remove Fire Overlay", true, desc = "Hides the flames in front of the camera while you are burning.")
    private val noWater by BooleanSetting("Remove Water Overlay", true, desc = "Hides the underwater texture over the screen.")
    private val noLava by BooleanSetting("Remove Lava Overlay", true, desc = "See through lava while you are in it, instead of its dense orange fog. The flames are Remove Fire Overlay.")
    private val noNausea by BooleanSetting("Remove Nausea Effect", true, desc = "Removes the screen warping and texture of nausea.")
    private val noPortal by BooleanSetting("Remove Portal Overlay", false, desc = "Hides the swirling Nether portal texture over the screen.")

    private val noLoading by BooleanSetting("Remove Loading Screen", false, desc = "Shows the world right away instead of \"Loading terrain...\" when you change islands. You still cannot move until it is loaded.")

    /** Overlays skipped, for the self-test. */
    var hiddenLava = 0
        private set
    var skippedLoading = 0
        private set
    var hiddenFire = 0
        private set
    var hiddenWater = 0
        private set

    /** The perspective to switch to, where vanilla would switch to [next]. */
    @JvmStatic
    fun nextPerspective(next: CameraType): CameraType =
        if (enabled && noFrontCamera && next == CameraType.THIRD_PERSON_FRONT) CameraType.FIRST_PERSON else next

    @JvmStatic
    fun hideFire(): Boolean = (enabled && noFire).also { if (it) hiddenFire++ }

    @JvmStatic
    fun hideWater(): Boolean = (enabled && noWater).also { if (it) hiddenWater++ }

    @JvmStatic
    fun hideLava(): Boolean = (enabled && noLava).also { if (it) hiddenLava++ }

    /** Only the screen: the client tells the server that it is ready at the same time as with it. */
    @JvmStatic
    fun hideLoading(): Boolean = (enabled && noLoading).also { if (it) skippedLoading++ }

    @JvmStatic
    fun hidePortal(): Boolean = enabled && noPortal

    /** The strength [effect] is drawn with for [entity]: 0 for yourself when its visuals are removed. */
    @JvmStatic
    fun effectBlend(entity: LivingEntity, effect: Holder<MobEffect>, value: Float): Float {
        if (value == 0f || !enabled || entity !== mc.player) return value
        return if (noNausea && effect == MobEffects.NAUSEA) 0f else value
    }
}
