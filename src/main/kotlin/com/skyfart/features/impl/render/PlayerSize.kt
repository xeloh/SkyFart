package com.skyfart.features.impl.render

import com.mojang.blaze3d.vertex.PoseStack
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Module
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.world.entity.player.Player
import kotlin.math.abs

/**
 * Player Size, the second part of the Animations & Size module ([ItemAnimations] holds these settings): client-side
 * player model size, one uniform scale or X/Y/Z, for yourself or every real player, optionally also in inventory and
 * other UI previews. A negative height turns the model upside down. The name tag above a scaled player moves with
 * the model's height. Edited in the Player Size tab of `/sf animations`.
 *
 * Ported from LayBalt-QOL's PlayerSize (The Unlicense), itself ported from Odin's dev size (BSD-3-Clause,
 * Copyright (c) 2025, odtheking): the scale in the player renderer's scale step. The uniform scale, the UI switch
 * and the name tag height are SkyFart's. Hooks: `AvatarRendererMixin`, `GuiEntityRendererMixin`.
 */
object PlayerSize {
    enum class Target(private val label: String) {
        SELF("Self Only"), ALL("All Players");
        override fun toString() = label
    }

    private val on = BooleanSetting("Player Size", false, desc = "Turns the player size on or off.")
    private val uniform = BooleanSetting("Uniform", true, desc = "One scale for width, height and depth.")
    private val scale = NumberSetting("Scale", 1f, -1.0..3.0, 0.05, desc = "Size of the model. Negative turns it upside down.", unit = "x")
        .withDependency { uniform.value }
    private val sizeX = NumberSetting("Width", 1f, -1.0..3.0, 0.05, desc = "Width scale (negative mirrors the model).", unit = "x")
        .withDependency { !uniform.value }
    private val sizeY = NumberSetting("Height", 1f, -1.0..3.0, 0.05, desc = "Height scale (negative turns the model upside down).", unit = "x")
        .withDependency { !uniform.value }
    private val sizeZ = NumberSetting("Depth", 1f, -1.0..3.0, 0.05, desc = "Depth scale (negative mirrors the model).", unit = "x")
        .withDependency { !uniform.value }
    private val target = SelectorSetting("Apply To", Target.SELF, desc = "Only your model, or every real player's.")
    private val inUi = BooleanSetting("Apply in Inventories/UI", false, desc = "Also scales the player preview in your inventory and other menus.")

    /** Registered on the Animations & Size module, which saves them. */
    val settings: List<Setting<*>> = listOf(on, uniform, scale, sizeX, sizeY, sizeZ, target, inUi)

    /** Setting names edited in the menu instead of the ClickGUI. */
    val MENU_SETTINGS = listOf("Player Size", "Uniform", "Scale", "Width", "Height", "Depth", "Apply To", "Apply in Inventories/UI")

    /** The menu's on/off switch for this part. */
    var partOn: Boolean
        get() = on.value
        set(value) { on.value = value }

    /** True while a player model is drawn into a UI preview (`GuiEntityRendererMixin`). */
    @JvmField
    var renderingUi = false

    private fun appliesTo(id: Int): Boolean {
        if (!ItemAnimations.enabled || !on.value) return false
        if (id <= 0) return false // no id yet, or a Profile Viewer model (FakePlayer)
        val self = mc.player ?: return false
        if (id == self.id) return true
        if (target.value == Target.SELF) return false
        val other = mc.level?.getEntity(id) as? Player ?: return false
        return other.uuid.version() == 4 // not NPCs and other fake players
    }

    private fun height() = if (uniform.value) scale.value else sizeY.value

    @JvmStatic
    fun scaleHook(state: AvatarRenderState, poseStack: PoseStack) {
        if (renderingUi && !inUi.value) return
        if (!appliesTo(state.id)) return
        val x = if (uniform.value) scale.value else sizeX.value
        val y = height()
        val z = if (uniform.value) scale.value else sizeZ.value
        if (y < 0) poseStack.translate(0f, y * 2, 0f)
        poseStack.scale(x, y, z)
    }

    /** Moves the name tag with the model's height, so it stays right above a shrunk or grown player. */
    @JvmStatic
    fun nameTag(state: AvatarRenderState) {
        val attachment = state.nameTagAttachment ?: return
        if (!appliesTo(state.id)) return
        val y = height()
        if (y == 1f) return
        // Upside down, the model hangs from y * 2 down to y, so its top (now its feet) sits at |y| of the height.
        state.nameTagAttachment = attachment.multiply(1.0, abs(y).toDouble(), 1.0)
    }
}

/** Hides [names] from [module]'s ClickGUI panel; they stay saved and are edited in a dedicated menu. */
fun hideMenuSettings(module: Module, names: List<String>) {
    for (name in names) (module.settings[name] as? RenderableSetting<*>)?.hidden = true
}
