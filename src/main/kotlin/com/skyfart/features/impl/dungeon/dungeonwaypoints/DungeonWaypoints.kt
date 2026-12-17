/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.dungeonwaypoints

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.scope
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.events.*
import com.skyfart.events.core.EventPriority
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import net.minecraft.world.phys.AABB

/**
 * Custom Waypoints for Dungeons
 * @author Bonsai
 */
object DungeonWaypoints : Module(
    name = "Dungeon Waypoints",
    category = Category.DUNGEONS,
    description = "Custom Waypoints for Dungeon Rooms."
) {
    var allowEdits by BooleanSetting("Allow Edits", false, desc = "Allows you to edit waypoints.")
    val allowTextEdit by BooleanSetting("Allow Text Edit", false, desc = "Allows you to set the text of a waypoint while sneaking.").withDependency { allowEdits }

    val titleScale by NumberSetting("Title Scale", 1f, 0.1..4.0, increment = 0.1f, desc = "The scale of the titles of waypoints.")
    val disableDepth get() = optional("Global Depth")

    private val editorHud by HUD("Editor HUD", "Shows information about the waypoint you're placing or looking at.", false, example = { drawWaypointEditorExample() }) {
        drawWaypointEditorHud()
    }

    private val settingsDropDown by DropdownSetting("Next Waypoint Settings", desc = "Shows settings for the next waypoint you place.")
    var waypointType by SelectorSetting("Waypoint Type", WaypointType.NONE, desc = "The type of waypoint you want to place.").withDependency { settingsDropDown }
    var color by ColorSetting("Color", Colors.MINECRAFT_GREEN, true, desc = "The color of the next waypoint you place.").withDependency { settingsDropDown }
    var filled by BooleanSetting("Filled", false, desc = "If the next waypoint you place should be 'filled'.").withDependency { settingsDropDown }

    /** Saved with each waypoint, in the format shared with Odin. Without an overlay every waypoint is depth-tested when drawn. */
    val depthCheck get() = optional("Depth check")
    var useBlockSize by BooleanSetting("Use block size", true, desc = "Use the size of the block you click for waypoint size.").withDependency { settingsDropDown }
    var sizeX by NumberSetting("Size X", 1.0, .1..5.0, 0.01, desc = "The X size of the next waypoint you place.").withDependency { !useBlockSize && settingsDropDown }
    var sizeY by NumberSetting("Size Y", 1.0, .1..5.0, 0.01, desc = "The Y size of the next waypoint you place.").withDependency { !useBlockSize && settingsDropDown }
    var sizeZ by NumberSetting("Size Z", 1.0, .1..5.0, 0.01, desc = "The Z size of the next waypoint you place.").withDependency { !useBlockSize && settingsDropDown }

    private val editModeSettings by DropdownSetting("Edit Mode Settings", desc = "Shows color settings for the cyclable edit-mode presets.")
    private var presetNone by ColorSetting("None Color", Colors.MINECRAFT_GREEN, true, "Color for \"None\" Waypoints").withDependency { editModeSettings }
    private var presetNormal by ColorSetting("Normal Color", Colors.MINECRAFT_RED, true, "Color for Normal Waypoints").withDependency { editModeSettings }
    private var presetSecret by ColorSetting("Secret Color", Colors.MINECRAFT_BLUE, true, "Color for cyclable preset 3.").withDependency { editModeSettings }
    private var presetEtherwarp by ColorSetting("Etherwarp Color", Colors.MINECRAFT_GOLD, true, "Color for cyclable preset 4.").withDependency { editModeSettings }
    private var cycleWaypointType by KeybindSetting("Cycle Waypoint", InputConstants.UNKNOWN, "Keybind to cycle the waypoint type.").withDependency { editModeSettings }
        .onPress {
            if (!allowEdits) return@onPress
            waypointType = WaypointType.entries[(waypointType.ordinal + 1) % WaypointType.entries.size]
            color = when (waypointType) {
                WaypointType.NONE -> presetNone
                WaypointType.NORMAL -> presetNormal
                WaypointType.SECRET -> presetSecret
                WaypointType.ETHERWARP -> presetEtherwarp
            }
            config?.save()
            modMessage("§aWaypoint type changed to §c${waypointType.label}§a.")
        }

    var selectedPackIds by ListSetting("Selected Waypoint Packs", mutableListOf<String>())
    var editPackId by StringSetting("Edit Waypoint Pack", "", length = 256, desc = "", placeholder = "").hide()
    var loadedPacks: MutableMap<String, MutableMap<String, MutableList<DungeonWaypoint>>> = mutableMapOf()
    var allActiveWaypoints: MutableMap<String, MutableList<DungeonWaypoint>> = mutableMapOf()

    private val packsButton by ActionSetting("Waypoint Packs", desc = "Create, pick, import and export your packs of waypoints.") { SkyFart.openScreen(WaypointPackSelectorScreen(mc.gui.screen())) }
    private val exportButton by ActionSetting("Export To Clipboard", desc = "Copies the pack you are editing as text to share.") { exportToClipboard() }
    private val importButton by ActionSetting("Import From Clipboard", desc = "Adds the waypoints in your clipboard (from SkyFart or Odin) as a new pack.") {
        val waypoints = DungeonWaypointConfig.decodeWaypoints() ?: return@ActionSetting modMessage("§cThe clipboard has no waypoints.")
        scope.launch(Dispatchers.IO) {
            val names = WaypointPackFileUtils.listPackNames()
            val name = generateSequence(1) { it + 1 }.map { "imported-$it" }.first { it !in names }
            if (importPack(name, waypoints)) modMessage("§aImported §f${waypoints.values.sumOf { it.size }} §awaypoints as the pack '§f$name§a'.")
        }
    }

    private val resetButton by ActionSetting("Reset Current Room", desc = "Resets the waypoints for the current room.") {
        val room = DungeonUtils.currentRoom ?: return@ActionSetting modMessage("§cRoom not found!")
        val waypoints = getEditableWaypoints(room)
        if (waypoints.isEmpty()) return@ActionSetting modMessage("§cCurrent room does not have any editable waypoints!")
        waypoints.clear()
        syncRoomToActive(room)
        scope.launch { saveWaypoints() }
        modMessage("§aSuccessfully reset current room!")
    }

    var lastEtherPos: BlockPos? = null
    var lastEtherTime = 0L

    private var packsLoaded = false

    init {
        onReceive<ClientboundPlayerPositionPacket> {
            SecretWaypoints.onEtherwarp(this)
        }

        on<SecretPickupEvent.Bat> {
            SecretWaypoints.onSecret(this)
        }

        on<SecretPickupEvent.Item> {
            SecretWaypoints.onSecret(this)
        }

        on<SecretPickupEvent.Interact> {
            SecretWaypoints.onSecret(this)
        }

        on<RoomEnterEvent> {
            room?.setWaypoints()
        }

        on<LevelEvent.Load> {
            if (!packsLoaded) {
                packsLoaded = true
                scope.launch(Dispatchers.IO) { loadWaypoints() }
            }
            resetClickedWaypoints()
            lastEtherPos = null
            lastEtherTime = 0L
        }

        on<RenderExtractEvent> (EventPriority.HIGHEST) {
            renderWaypoints(this)
        }

        on<InputEvent> {
            handleEditorInput(this)
        }
    }

    enum class WaypointType {
        NONE, NORMAL, SECRET, ETHERWARP
    }

    data class DungeonWaypoint(
        val blockPos: BlockPos, val color: Color, val filled: Boolean,
        val depth: Boolean, val aabb: AABB, val title: String? = null,
        var type: WaypointType? = null, @Transient var isClicked: Boolean = false,
    ) {
        inline val isSecret: Boolean get() = type == WaypointType.SECRET
    }

    override fun onKeybind() {
        allowEdits = !allowEdits
        config?.save()
        modMessage("Dungeon Waypoint editing ${if (allowEdits) "§aenabled" else "§cdisabled"}§r!")
    }
}
