/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.CheckmarkUpdateEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.dungeon.map.tile.MapCheckmark
import com.skyfart.features.impl.dungeon.map.tile.RoomType
import com.skyfart.utils.alert
import com.skyfart.utils.equalsOneOf
import com.skyfart.utils.skyblock.dungeon.DungeonUtils

object RoomClear : Module(
    name = "Room Clear",
    category = Category.DUNGEONS,
    description = "Notifies you when a room is cleared in dungeons."
) {
    private val mode by SelectorSetting("Mode", Mode.BOTH, desc = "Notification for when a room turns green or white.")
    enum class Mode { BOTH, GREEN, WHITE }

    init {
        on<CheckmarkUpdateEvent> {
            if (DungeonUtils.currentRoom != room || !checkmark.equalsOneOf(MapCheckmark.GREEN, MapCheckmark.WHITE)) return@on
            if (room.type == RoomType.FAIRY || room.type == RoomType.ENTRANCE) return@on

            if (mode == Mode.BOTH || (mode == Mode.GREEN && checkmark == MapCheckmark.GREEN) || (mode == Mode.WHITE && checkmark == MapCheckmark.WHITE))
                alert(if (checkmark == MapCheckmark.GREEN) "§aRoom Complete!" else "Room Cleared!")
        }
    }
}
