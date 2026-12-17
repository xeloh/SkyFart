/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.dungeonwaypoints

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.events.InputEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.features.impl.dungeon.dungeonwaypoints.DungeonWaypoints.DungeonWaypoint
import com.skyfart.features.impl.dungeon.dungeonwaypoints.DungeonWaypoints.WaypointType
import com.skyfart.features.impl.dungeon.map.tile.DungeonRoom
import com.skyfart.features.impl.render.EtherwarpDisplay
import com.skyfart.utils.*
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawBoxes
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

fun DungeonWaypoints.renderWaypoints(event: RenderExtractEvent) {
    if (!DungeonUtils.inClear) return
    val room = DungeonUtils.currentRoom ?: return
    event.drawBoxes(room.waypoints, disableDepth)
    room.waypoints.forEach { waypoint ->
        if (waypoint.isClicked || waypoint.title == null) return@forEach
        event.drawText(
            waypoint.title, waypoint.blockPos.center.add(0.0, 0.1 * titleScale, 0.0),
            titleScale, waypoint.depth
        )
    }

    reachPosition?.takeIf { allowEdits }?.let { pos ->
        event.drawStyledBox(relativeAabbAt(pos).move(pos), color.withAlpha(0.3f), style = if (filled) BoxStyle.FILLED else BoxStyle.OUTLINE, depthCheck)
    }
}

private fun DungeonWaypoints.cacheEtherwarpTarget() {
    EtherwarpDisplay.etherwarpTarget()?.let {
        lastEtherTime = System.currentTimeMillis()
        lastEtherPos = it
    }
}

fun DungeonWaypoints.handleEditorInput(event: InputEvent) {
    if (event.key.type != InputConstants.Type.MOUSE || event.key.value != InputConstants.MOUSE_BUTTON_RIGHT || mc.gui.screen() != null) return
    cacheEtherwarpTarget()
    if (!allowEdits) return
    val room = DungeonUtils.currentRoom ?: return
    val pos = reachPosition ?: return
    val blockPos = room.getRelativeCoords(pos)
    val visibleWaypoint = room.waypoints.firstOrNull { it.blockPos == pos }
    val editableWaypoints = getEditableWaypoints(room)
    val editableWaypoint = editableWaypoints.firstOrNull { it.blockPos == blockPos }
    if (visibleWaypoint != null && editableWaypoint == null) {
        modMessage("§eThat waypoint belongs to another active pack. Switch edit packs to change it.")
        return
    }
    if (allowTextEdit && mc.player?.isCrouching == true) {
        openWaypointTitlePrompt(room, blockPos, room.getRelativeAABB(relativeAabbAt(pos)), editableWaypoints)
        return
    }
    if (editableWaypoints.removeIf { it.blockPos == blockPos }) {
        devMessage("Removed waypoint at $blockPos")
        syncRoomToActive(room)
        SkyFart.scope.launch { saveWaypoints() }
        return
    }
    editableWaypoints.add(createWaypoint(blockPos, room.getRelativeAABB(relativeAabbAt(pos))))
    devMessage("Added waypoint at $blockPos")
    syncRoomToActive(room)
    SkyFart.scope.launch { saveWaypoints() }
}

val reachPosition: BlockPos?
    get() {
        val hitResult = mc.hitResult
        return when {
            hitResult?.type == HitResult.Type.MISS -> EtherwarpDisplay.blockAtLook(5.0)
            hitResult is BlockHitResult -> hitResult.blockPos
            else -> null
        }
    }

private fun DungeonWaypoints.openWaypointTitlePrompt(
    room: DungeonRoom,
    blockPos: BlockPos,
    aabb: AABB,
    editableWaypoints: MutableList<DungeonWaypoint>,
) {
    mc.setScreenAndShow(TextPromptScreen("Waypoint Name").setCallback { text ->
        editableWaypoints.removeIf { it.blockPos == blockPos }
        editableWaypoints.add(createWaypoint(blockPos, aabb, text))
        devMessage("Added waypoint with $text at $blockPos")
        syncRoomToActive(room)
        mc.gui.setScreen(null)
        SkyFart.scope.launch { saveWaypoints() }
    })
}

private fun DungeonWaypoints.createWaypoint(blockPos: BlockPos, aabb: AABB, title: String? = null) = DungeonWaypoint(
    blockPos = blockPos,
    color = color,
    filled = filled,
    depth = depthCheck,
    aabb = aabb,
    title = title,
    type = waypointType.takeIf { it != WaypointType.NONE },
)

fun DungeonWaypoints.relativeAabbAt(pos: BlockPos): AABB =
    if (!useBlockSize) AABB(BlockPos.ZERO).inflate((sizeX - 1.0) / 2.0, (sizeY - 1.0) / 2.0, (sizeZ - 1.0) / 2.0)
    else pos.getBlockBounds() ?: AABB(BlockPos.ZERO)
