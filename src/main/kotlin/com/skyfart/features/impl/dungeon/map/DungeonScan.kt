/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.map

import com.google.gson.reflect.TypeToken
import com.skyfart.SkyFart.ioDispatcher
import com.skyfart.SkyFart.mc
import com.skyfart.SkyFart.scope
import com.skyfart.events.FloorEnterEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.MapUpdateEvent
import com.skyfart.events.RoomEnterEvent
import com.skyfart.events.core.EventBus
import com.skyfart.events.core.on
import com.skyfart.features.impl.dungeon.map.tile.*
import com.skyfart.utils.Color
import com.skyfart.utils.Color.Companion.darker
import com.skyfart.utils.IVec2
import com.skyfart.utils.JsonResourceLoader.defaultGson
import com.skyfart.utils.skyblock.dungeon.Floor
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

object DungeonScan {

    const val ROOM_SPACING = 4

    var roomSize = 16
    val roomGap: Int get () = roomSize + ROOM_SPACING

    val connectionGap: Int get() = roomSize + ROOM_SPACING / 2
    var startX = 5
    var startY = 5

    val tiles: Array<DungeonTile> = Array(36) { index -> DungeonTile(position = IVec2(x = index % 6, z = index / 6)) }
    val rooms: CopyOnWriteArrayList<DungeonRoom> = CopyOnWriteArrayList()
    val doors: ConcurrentHashMap<IVec2, DungeonDoor> = ConcurrentHashMap()

    val viewableDoors = CopyOnWriteArrayList<Pair<DungeonDoor, Color>>()
    val pathHints = CopyOnWriteArrayList<DungeonTile>()

    val directions = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    init {
        on<LevelEvent.Load> { reset() }
        on<FloorEnterEvent> { initClient(floor) }

        on<RoomEnterEvent> { room?.let { updateViewableDoors() } }
        on<MapUpdateEvent> { updateViewableDoors() }

        listOf(WorldScan, MapScan).forEach { EventBus.subscribe(it) }
    }

    private fun reset() {
        repeat(36) { index -> tiles[index] = DungeonTile(position = IVec2(x = index % 6, z = index / 6)) }
        rooms.clear()
        doors.clear()
        viewableDoors.clear()
        pathHints.clear()
        roomSize = 16
        startX = 5
        startY = 5
    }

    fun initClient(floor: Floor) {
        roomSize = if (floor.floorNumber <= 3) 18 else 16

        startX = when {
            floor.floorNumber <= 1 -> 22
            floor.floorNumber <= 3 -> 11
            else -> 5
        }

        startY = when (floor.floorNumber) {
            0 -> 22
            4 -> 16
            in 1..3 -> 11
            else -> 5
        }
    }

    fun refresh() {
        updateViewableDoors()
        DungeonMap.hints.update()
    }

    fun updateViewableDoors() {
        pathHints.clear()
        for ((_, door) in doors) {
            val originTile = tiles[door.originTileIndex]
            val destTile = tiles[door.destinationTileIndex]
            val originView = originTile.room?.isViewable == true
            val destView = destTile.room?.isViewable == true
            if (!originView && !destView) continue

            (if (originTile.room?.isViewable != true) originTile else if (destTile.room?.isViewable != true) destTile else null)?.let {
                pathHints.add(it)
            }

            door.color = when (door.type) {
                DoorType.Wither -> DungeonMap.witherDoorColor
                DoorType.Blood -> if (!originView || !destView) DungeonMap.bloodDoorColor.darker(0.5f) else DungeonMap.bloodDoorColor
                DoorType.Fairy -> DungeonMap.fairyDoorColor
                else -> {
                    if (!originView || !destView) DungeonMap.unknownDoorColor
                    else listOfNotNull(originTile.room, destTile.room)
                        .firstOrNull { it.type != RoomType.NORMAL && it.type != RoomType.FAIRY }
                        ?.type?.let { room -> roomTypeColor(room) } ?: DungeonMap.normalDoorColor
                }
            }
        }
    }
}
