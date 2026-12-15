package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3

/**
 * Stops other real players from being drawn: all of them, those near you, near the world spawn or near your fishing
 * bobber, or everyone while you are in a dungeon or Kuudra. NPCs (fake players) are never hidden. Only drawing is
 * affected. Hook: `EntityRenderDispatcherMixin`.
 *
 * The real-player check (UUID version 4) and the distance rule are ported from Odin's HidePlayers (BSD-3-Clause,
 * Copyright (c) 2025, odtheking), also in LayBalt-QOL (The Unlicense); the other rules are SkyFart's.
 */
object HidePlayers : Module(
    name = "Hide Players",
    category = Category.RENDER,
    description = "Hides other players: all, near you, near spawn or your bobber, or in dungeons and Kuudra.",
) {
    override val legacySettings: Map<String, String> get() = mapOf("Hide Near Fishing Bobber" to "Hide Near Bobber")

    private val hideAll by BooleanSetting("Hide All Players", false, desc = "Hides every other player.")
    private val withinDistance by BooleanSetting("Hide Within Distance", true, desc = "Hides players close to you.")
    private val distance by NumberSetting("Distance", 3f, 0.5..32.0, 0.5, desc = "Players closer than this are hidden.", unit = " blocks")
        .withDependency { withinDistance }
    private val nearSpawn by BooleanSetting("Hide Near World Spawn", false, desc = "Hides players standing near the world spawn, where everyone arrives.")
    private val spawnRadius by NumberSetting("Spawn Radius", 12f, 2.0..48.0, 1, desc = "How close to the spawn counts as near.", unit = " blocks")
        .withDependency { nearSpawn }
    private val nearBobber by BooleanSetting("Hide Near Bobber", false, desc = "Hides players near your fishing bobber.")
    private val bobberRadius by NumberSetting("Bobber Radius", 4f, 1.0..16.0, 0.5, desc = "How close to your bobber counts as near.", unit = " blocks")
        .withDependency { nearBobber }
    private val inDungeons by BooleanSetting("Hide in Dungeons", false, desc = "Hides every other player while you are in a dungeon.")
    private val inKuudra by BooleanSetting("Hide in Kuudra", false, desc = "Hides every other player while you are in Kuudra.")

    @JvmStatic
    fun hide(entity: Entity): Boolean {
        if (!enabled || entity !is Player) return false
        val self = mc.player ?: return false
        if (entity === self || entity.uuid.version() != 4) return false
        if (hideAll) return true
        if (inDungeons && SkyBlockLocation.inDungeon) return true
        if (inKuudra && SkyBlockLocation.inKuudra) return true
        if (withinDistance && entity.distanceToSqr(self) <= distance * distance) return true
        if (nearSpawn) {
            val spawn = mc.level?.respawnData?.pos()
            if (spawn != null && entity.distanceToSqr(Vec3.atBottomCenterOf(spawn)) <= spawnRadius * spawnRadius) return true
        }
        if (nearBobber) {
            val hook = self.fishing
            if (hook != null && entity.distanceToSqr(hook) <= bobberRadius * bobberRadius) return true
        }
        return false
    }
}
