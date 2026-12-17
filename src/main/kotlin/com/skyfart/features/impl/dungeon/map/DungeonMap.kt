/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.map

import com.skyfart.utils.render.keepPose
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.dungeon.map.tile.DungeonRoom
import com.skyfart.utils.Color
import com.skyfart.utils.Color.Companion.darker
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.Colors
import com.skyfart.utils.IVec2
import com.skyfart.utils.render.hollowFill
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.client.gui.GuiGraphicsExtractor

object DungeonMap : Module(
    name = "Dungeon Map",
    category = Category.DUNGEONS,
    description = "Displays the dungeon map."
) {
    private val disableBoss by BooleanSetting("Disable in Boss", true, desc = "Disables the map during boss fights.")

    val backgroundOutline by ColorSetting("Background Outline", Colors.BLACK, true, desc = "The color of the background border.")
    val backgroundColor by ColorSetting("Background Color", Colors.BLACK.withAlpha(0.1f), true, desc = "Background color of the map.")
    val roomText by SelectorSetting("Room Text", RoomTextOption.BOTH, desc = "What to display on the rooms.")

    enum class RoomTextOption { BOTH, ROOM_NAME, ROOM_SECRETS }
    val textScaling by NumberSetting("Text Scaling", 0.45f, 0.1..1.0, 0.05f, desc = "Scale of room name text.")

    private val playerDropdown by DropdownSetting("Player Settings", desc = "Shows settings for player name labels on the map.")
    val playerNamesScaling by NumberSetting("Player Names Scaling", 0.75f, 0.1..2.0, 0.05f, desc = "Scale of player name labels.").withDependency { playerDropdown }
    val playerNameColor by ColorSetting("Player Name Color", Color(70, 70, 70), true, desc = "Color of player name labels.").withDependency { playerDropdown }
    val playerHead by BooleanSetting("Own Player Head", desc = "Shows the player head on the map.").withDependency { playerDropdown }
    val playerHeadScale by NumberSetting("Player Head Scale",1f,0.5..2.0,0.1, desc = "Scale of rendered player heads").withDependency { playerDropdown && playerHead }
    val playerHeadBackgroundScale by NumberSetting("Player Class Color Size",1,0..2, desc = "Scale of rendered player head background").withDependency { playerDropdown && playerHead }
    val playerPointerScale by NumberSetting("Player Pointer Scale",1f,0.5..2.0,0.1, desc = "Scale of rendered player head background").withDependency { playerDropdown && !playerHead }

    private val roomDropdown by DropdownSetting("Room Settings", desc = "Shows color settings for the different room types.")
    val normalRoomColor by ColorSetting("Normal Room", Color(107, 58, 17), true, desc = "Color of normal rooms.").withDependency { roomDropdown }
    val puzzleRoomColor by ColorSetting("Puzzle Room", Color(117, 0, 133), true, desc = "Color of puzzle rooms.").withDependency { roomDropdown }
    val trapRoomColor by ColorSetting("Trap Room", Color(216, 127, 51), true, desc = "Color of trap rooms.").withDependency { roomDropdown }
    val bloodRoomColor by ColorSetting("Blood Room", Color(255, 0, 0), true, desc = "Color of blood rooms.").withDependency { roomDropdown }
    val entranceRoomColor by ColorSetting("Entrance Room", Color(20, 133, 0), true, desc = "Color of entrance rooms.").withDependency { roomDropdown }
    val fairyRoomColor by ColorSetting("Fairy Room", Color(224, 0, 255), true, desc = "Color of fairy rooms.").withDependency { roomDropdown }
    val championRoomColor by ColorSetting("Champion Room", Color(254, 223, 0), true, desc = "Color of champion rooms.").withDependency { roomDropdown }
    val pendingRoomColor by ColorSetting("Pending Room", Color(55, 65, 90), true, desc = "Color of rooms you have entered that the map scan has not reported yet (no doors or map info).").withDependency { roomDropdown }
    val unknownRoomColor by ColorSetting("Unknown Room", Color(40, 40, 40), true, desc = "Color of unknown rooms hinted by a door with no discovered room on the other side.").withDependency { roomDropdown }

    private val doorDropdown by DropdownSetting("Door Settings", desc = "Shows color settings for the different door types.")
    val normalDoorColor by ColorSetting("Normal Door", Color(107, 58, 17).darker(), true, desc = "Color of normal doors.").withDependency { doorDropdown }
    val witherDoorColor by ColorSetting("Wither Door", Colors.BLACK, true, desc = "Color of wither doors.").withDependency { doorDropdown }
    val bloodDoorColor by ColorSetting("Blood Door", Color(255, 0, 0), true, desc = "Color of blood room doors.").withDependency { doorDropdown }
    val fairyDoorColor by ColorSetting("Fairy Door", Color(224, 0, 255).darker(), true, desc = "Color of fairy room doors.").withDependency { doorDropdown }
    val unknownDoorColor by ColorSetting("Unknown Door", Color(40, 40, 40).darker(), true, desc = "Color of doors with no discovered room on the other side.").withDependency { doorDropdown }

    /** Draws the rooms behind doors you have not opened yet. */
    var hints: RoomHints = RoomHints.Plain

    private val exampleRooms by lazy { buildExampleRooms() }
    private val exampleDoors by lazy { buildExampleDoors() }
    private const val MAP_PX = 128

    private val mapHud by HUD("Dungeon Map", "Displays the dungeon map.", false, example = {
        drawMapFrame {
            pose().translate(5f, 5f)
            renderMap(exampleRooms, exampleDoors, emptyList())
        }
        MAP_PX to MAP_PX
    }) {
        if (!DungeonUtils.inDungeons || (disableBoss && DungeonUtils.inBoss)) return@HUD
        drawMapFrame {
            pose().translate(DungeonScan.startX.toFloat(), DungeonScan.startY.toFloat())
            pose().scale(DungeonScan.roomSize / 16f)

            renderMap(DungeonScan.rooms, DungeonScan.doors.values, DungeonScan.pathHints)

            if (!DungeonUtils.inBoss) renderPlayers()
        }
    }

    private inline fun GuiGraphicsExtractor.drawMapFrame(content: GuiGraphicsExtractor.() -> Unit) {
        fill(0, 0, MAP_PX, MAP_PX, backgroundColor.rgba)
        hollowFill(0, 0, MAP_PX, MAP_PX, 1, backgroundOutline)
        keepPose {
            content()
        }
    }

}
