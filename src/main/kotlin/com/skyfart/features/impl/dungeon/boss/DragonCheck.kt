/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.SkyFart.mc
import com.skyfart.events.EntityEvent
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.modMessage
import net.minecraft.world.entity.boss.enderdragon.EnderDragon
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.item.Items
import java.util.*

object DragonCheck {

    val dragonHealthMap = mutableMapOf<UUID, Pair<EnderDragon, Float>>()

    fun dragonUpdate(event: EntityEvent.SetData) {
        val entity = event.entity as? EnderDragon ?: return
        val dragonHealth = (event.synchedDataValues.find { it.id == 9 }?.value as? Float) ?: return
        dragonHealthMap[entity.uuid] = Pair(entity, dragonHealth)

        WitherDragonsEnum.entries.firstOrNull { it.entityUUID == entity.uuid }?.let {
            if (dragonHealth <= 0 && it.state != WitherDragonState.DEAD) it.setDead(true)
        }
    }

    fun dragonSpawn(event: EntityEvent.Add) {
        WitherDragonsEnum.entries.find { it.aabbDimensions.contains(event.entity.position()) }?.setAlive(event.entity.uuid)
    }

    fun dragonSprayed(event: EntityEvent.SetItemSlot) {
        if (event.stack.item != Items.PACKED_ICE) return
        val sprayedEntity = event.entity as? ArmorStand ?: return

        WitherDragonsEnum.entries.forEach { dragon ->
            val entity = mc.level?.getEntity(dragon.entityUUID ?: return@forEach) as? EnderDragon ?: return@forEach
            if (dragon.isSprayed || dragon.state != WitherDragonState.ALIVE || sprayedEntity.distanceTo(entity) > 8) return@forEach

            if (WitherDragons.sendSpray) {
                modMessage("§${dragon.colorCode}${dragon.name} §fdragon was sprayed in §c${(ServerTick.now - dragon.spawnedTime).let { 
                    "$it §ftick${if (it > 1) "s" else ""}" 
                }}.")
            }
            dragon.isSprayed = true
        }
    }
}

