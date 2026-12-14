/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.WorldRenderer
import com.skyfart.utils.skyblock.SlayerTracker
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB

/**
 * Slayer quality of life: boxes around Slayer minibosses, a title and sound when one spawns near you, and the time
 * your Slayer boss took from spawn to kill, printed in chat.
 *
 * Ported from DulkirMod-Fabric's MiniBossHighlight and BossTimer (MPL-2.0): the miniboss names and box sizes
 * (boxes hang below the name tag), and the spawn-to-kill time. Changed: the spawn alert watches for new miniboss
 * name tags near you instead of an explosion sound, and boxes can show through walls.
 */
object SlayerHelper : Module(
    name = "Slayer Helper",
    category = Category.RENDER,
    description = "Boxes and alerts for Slayer minibosses, and your boss kill time in chat.",
) {
    private val boxMinibosses by BooleanSetting("Miniboss Boxes", true, desc = "Draws a box around Slayer minibosses while you have a Slayer quest.")
    private val boxColor by ColorSetting("Box Color", Color(85, 255, 85, 1f), allowAlpha = true, desc = "Color of the miniboss boxes.")
        .withDependency { boxMinibosses }
    private val boxThickness by NumberSetting("Box Thickness", 3f, 1.0..8.0, 0.5, desc = "Line width in pixels.", unit = "px")
        .withDependency { boxMinibosses }
    private val throughWalls by BooleanSetting("Through Walls", true, desc = "Shows miniboss boxes behind blocks.")
        .withDependency { boxMinibosses }
    private val spawnAlert by BooleanSetting("Spawn Alert", true, desc = "Shows a title and plays a sound when a miniboss spawns near you.")
    private val alertRange by NumberSetting("Alert Range", 12, 4..32, 1, desc = "How close a new miniboss must be to alert you.", unit = " blocks")
        .withDependency { spawnAlert }
    private val killTime by BooleanSetting("Kill Time", true, desc = "Prints how long your Slayer boss took from spawn to kill.")

    private data class Miniboss(val name: String, val box: AABB)

    private val zombie = AABB(-0.4, -1.9, -0.4, 0.4, 0.1, 0.4)
    private val spider = AABB(-0.7, -1.2, -0.7, 0.7, -0.3, 0.7)
    private val wolf = AABB(-0.4, -0.85, -0.4, 0.4, 0.0, 0.4)
    private val enderman = AABB(-0.4, -2.9, -0.4, 0.4, 0.0, 0.4)
    private val blaze = AABB(-0.4, -2.0, -0.4, 0.4, -0.2, 0.4)

    private val minibosses = listOf(
        Miniboss("Revenant Sycophant", zombie), Miniboss("Revenant Champion", zombie), Miniboss("Deformed Revenant", zombie),
        Miniboss("Atoned Champion", zombie), Miniboss("Atoned Revenant", zombie),
        Miniboss("Tarantula Vermin", spider), Miniboss("Tarantula Beast", spider), Miniboss("Mutant Tarantula", spider),
        Miniboss("Pack Enforcer", wolf), Miniboss("Sven Follower", wolf), Miniboss("Sven Alpha", wolf),
        Miniboss("Voidling Devotee", enderman), Miniboss("Voidling Radical", enderman), Miniboss("Voidcrazed Maniac", enderman),
        Miniboss("Flare Demon", blaze), Miniboss("Kindleheart Demon", blaze), Miniboss("Burningsoul Demon", blaze),
    )

    /** Name tag entity id to miniboss, refreshed every tick. */
    private val tracked = HashMap<Int, Miniboss>()
    private val alerted = HashSet<Int>()

    init {
        ClientTickEvents.END_CLIENT_TICK.register { scan() }
        WorldRenderer.onRender {
            if (!enabled || !boxMinibosses || tracked.isEmpty()) return@onRender
            val level = mc.level ?: return@onRender
            for ((id, miniboss) in tracked) {
                val tag = level.getEntity(id) ?: continue
                wireBox(miniboss.box.move(tag.getPosition(partialTick)), boxColor, boxThickness, throughWalls)
            }
        }
        SlayerTracker.onKill { type, millis ->
            if (enabled && killTime) modMessage("§f${type.ifEmpty { "Slayer boss" }}§7 killed in §f${"%.2f".format(millis / 1000.0)}s§7.")
        }
    }

    private fun scan() {
        val level = mc.level
        val player = mc.player
        if (!enabled || level == null || player == null || !SlayerTracker.questActive) {
            tracked.clear()
            alerted.clear()
            return
        }
        tracked.clear()
        for (entity in level.entitiesForRendering()) {
            if (entity !is ArmorStand || !entity.hasCustomName()) continue
            val name = ChatFormatting.stripFormatting(entity.customName?.string ?: continue) ?: continue
            val miniboss = minibosses.firstOrNull { name.contains(it.name) } ?: continue
            tracked[entity.id] = miniboss
            if (spawnAlert && alerted.add(entity.id) && entity.distanceTo(player) <= alertRange) alert(miniboss)
        }
        alerted.retainAll(tracked.keys)
    }

    private fun alert(miniboss: Miniboss) {
        val hud = mc.gui.hud
        hud.setTimes(2, 25, 5)
        hud.setTitle(Component.literal("MINIBOSS").withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
        hud.setSubtitle(Component.literal(miniboss.name).withStyle(ChatFormatting.WHITE))
        mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f, 1f))
    }
}
