/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.dungeonwaypoints

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.label
import com.skyfart.features.impl.dungeon.dungeonwaypoints.DungeonWaypoints.DungeonWaypoint
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.WorldRenderer
import com.skyfart.utils.render.textDim
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.toFixed
import net.minecraft.client.gui.GuiGraphicsExtractor

fun GuiGraphicsExtractor.drawWaypointEditorExample(): Pair<Int, Int> =
    drawEditorHud(
        title = "§fEditing Waypoints §8|§f Placing",
        text = "§fType: §5Normal§7, §r#${Colors.MINECRAFT_RED.hex()}§7, §3Outline§7${depthText(false)}, §2Block Size",
        color = Colors.MINECRAFT_RED,
    )

fun GuiGraphicsExtractor.drawWaypointEditorHud() {
    if (!DungeonWaypoints.allowEdits) return

    val room = DungeonUtils.currentRoom ?: return
    val pos = reachPosition ?: return

    val hoveredWaypoint = room.waypoints.firstOrNull { it.blockPos == pos }
    drawEditorHud(
        title = "§fEditing Waypoints §8|§f ${if (hoveredWaypoint == null) "Placing" else "Viewing"}",
        text = hoveredWaypoint?.describe() ?: DungeonWaypoints.describeNextWaypoint(),
        color = hoveredWaypoint?.color ?: DungeonWaypoints.color,
    )
}

private fun GuiGraphicsExtractor.drawEditorHud(title: String, text: String, color: Color): Pair<Int, Int> {
    val textWidth = textDim(text, 0, 10, color).first

    centeredText(mc.font, title, textWidth / 2, 0, Colors.WHITE.rgba)
    return textWidth to 19
}

/** Only worth a word where a waypoint can be drawn without a depth check. */
private fun depthText(depth: Boolean) = WorldRenderer.overlay?.let { ", ${if (depth) "§2Depth Check" else "§cNo Depth Check"}§7" }.orEmpty()

private fun DungeonWaypoints.describeNextWaypoint(): String = buildString {
    append("§fType: §5${waypointType.label}")
    append("§7, §r#${color.hex()}§7")
    append(", ${if (filled) "§2Filled" else "§3Outline"}")
    append("§7${depthText(depthCheck)}, ${if (useBlockSize) "§2Block Size" else "§3Size: ${sizeX.toFixed(2)}x${sizeY.toFixed(2)}x${sizeZ.toFixed(2)}"}")
}

private fun DungeonWaypoint.describe(): String = buildString {
    append("§fType: §5${type?.label ?: "None"}")
    append("§7, §r#${color.hex()}§7")
    title?.takeIf(String::isNotBlank)?.let { append(", §fTitle: §a$it§7") }
    append(", ${if (filled) "§2Filled" else "§3Outline"}")
    append("§7${depthText(depth)}, §3Size: ${"${(aabb.maxX - aabb.minX).toFixed(2)}x${(aabb.maxY - aabb.minY).toFixed(2)}x${(aabb.maxZ - aabb.minZ).toFixed(2)}"}")
}
