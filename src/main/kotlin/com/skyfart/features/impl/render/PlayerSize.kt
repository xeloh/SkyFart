package com.skyfart.features.impl.render

import com.mojang.blaze3d.vertex.PoseStack
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.world.entity.player.Player

/**
 * Client-side player model size: one uniform scale or X/Y/Z, for yourself or every real player, optionally also in
 * inventory and other UI previews. A negative height turns the model upside down. Edited in the Animations & Size
 * menu (`/sf animations`, Player Size tab).
 *
 * Ported from LayBalt-QOL's PlayerSize (The Unlicense), itself ported from Odin's dev size (BSD-3-Clause,
 * Copyright (c) 2025, odtheking): the scale in the player renderer's scale step. The uniform scale and the UI
 * switch are SkyFart's. Hooks: `AvatarRendererMixin`, `GuiEntityRendererMixin`.
 */
object PlayerSize : Module(
    name = "Player Size",
    category = Category.RENDER,
    description = "Client-side player model size. Edit it in /sf animations (Player Size tab).",
) {
    enum class Target(private val label: String) {
        SELF("Self Only"), ALL("All Players");
        override fun toString() = label
    }

    private val openMenu by ActionSetting("Open Menu", desc = "Opens the Animations & Size menu (also /sf animations).") { AnimationsScreen.open(AnimationsScreen.Tab.PLAYER_SIZE) }

    val uniform by BooleanSetting("Uniform", true, desc = "One scale for width, height and depth.")
    val scale by NumberSetting("Scale", 1f, -1.0..3.0, 0.05, desc = "Size of the model. Negative turns it upside down.", unit = "x")
        .withDependency { uniform }
    val sizeX by NumberSetting("Width", 1f, -1.0..3.0, 0.05, desc = "Width scale (negative mirrors the model).", unit = "x")
        .withDependency { !uniform }
    val sizeY by NumberSetting("Height", 1f, -1.0..3.0, 0.05, desc = "Height scale (negative turns the model upside down).", unit = "x")
        .withDependency { !uniform }
    val sizeZ by NumberSetting("Depth", 1f, -1.0..3.0, 0.05, desc = "Depth scale (negative mirrors the model).", unit = "x")
        .withDependency { !uniform }
    val target by SelectorSetting("Apply To", Target.SELF, desc = "Only your model, or every real player's.")
    val inUi by BooleanSetting("Apply in Inventories/UI", false, desc = "Also scales the player preview in your inventory and other menus.")

    /** Setting names edited in the menu instead of the ClickGUI. */
    val MENU_SETTINGS = listOf("Uniform", "Scale", "Width", "Height", "Depth", "Apply To", "Apply in Inventories/UI")

    init {
        hideMenuSettings(this, MENU_SETTINGS)
    }

    /** True while a player model is drawn into a UI preview (`GuiEntityRendererMixin`). */
    @JvmField
    var renderingUi = false

    @JvmStatic
    fun scaleHook(state: AvatarRenderState, poseStack: PoseStack) {
        if (!enabled) return
        if (renderingUi && !inUi) return
        val self = mc.player ?: return
        if (state.id != self.id) {
            if (target == Target.SELF) return
            val other = mc.level?.getEntity(state.id) as? Player ?: return
            if (other.uuid.version() != 4) return // NPCs and other fake players
        }
        val x = if (uniform) scale else sizeX
        val y = if (uniform) scale else sizeY
        val z = if (uniform) scale else sizeZ
        if (y < 0) poseStack.translate(0f, y * 2, 0f)
        poseStack.scale(x, y, z)
    }
}

/** Hides [names] from [module]'s ClickGUI panel; they stay saved and are edited in a dedicated menu. */
fun hideMenuSettings(module: Module, names: List<String>) {
    for (name in names) (module.settings[name] as? com.skyfart.clickgui.settings.RenderableSetting<*>)?.hidden = true
}
