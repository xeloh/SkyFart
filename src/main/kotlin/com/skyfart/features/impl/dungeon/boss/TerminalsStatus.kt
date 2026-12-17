/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.EntityEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Colors
import com.skyfart.utils.addVec
import com.skyfart.utils.containsOneOf
import com.skyfart.utils.render.*
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.M7Phases
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** The box fill and the distance limit come from LayBalt-QOL's Terminal ESP (The Unlicense), which was a module of its own. */
object TerminalsStatus : Module(
    name = "Terminals Status",
    category = Category.DUNGEONS,
    description = "Marks the terminals, devices and levers that are still inactive, and shows how many are done."
) {
    override val legacyNames get() = listOf("Terminal ESP")

    private val hud by HUD("Term Info", "Shows information about the terminals, levers and devices in the dungeon.", example = {
        drawTermInfo()
        getStringWidth("§Levers §a0§8/§a5") to 36
    }) {
        if (DungeonUtils.inBoss && shouldRender) drawTermInfo()
    }

    private fun GuiGraphicsExtractor.drawTermInfo() {
        text("§6Levers ${if (levers == 2) "§a" else "§c"}${levers}§8/§a2", 0, 0, Colors.WHITE)
        text("§6Terms ${if ((section == 2 && terminals == 5) || (section != 2 && terminals == 4)) "§a" else "§c"}${terminals}§8/§a${if (section == 2) 5 else 4}", 0, 9, Colors.WHITE)
        text("§6Device ${if (device) "§a✔" else "§c✘"}", 0, 18, Colors.WHITE)
        text("§6Gate ${if (gate) "§a✔" else "§c✘"}", 0, 27, Colors.WHITE)
    }
    private val show by SelectorSetting("Show", Show.All, desc = "Which inactive waypoints to show.")
    private val style by SelectorSetting("Style", Style.Full, desc = "How the inactive waypoints are rendered.")
    private val boxStyle by SelectorSetting("Box Style", BoxStyle.OUTLINE, desc = "How the boxes are drawn: filled, an outline, or both.").withDependency { style.box }
    private val distance by NumberSetting("Distance", 0, 0..150, 5, desc = "Only marks what is this close; about 60 is one section. 0: everything.", unit = " blocks")
    private val color by ColorSetting("Waypoint color", Colors.MINECRAFT_YELLOW, true, desc = "The color of the waypoints.")
    private val throughWalls get() = optional("Through Walls")
    private val hideDefault by BooleanSetting("Hide Default", true, desc = "Hides Hypixel's floating names above inactive waypoints.")

    private enum class Show(private val displayName: String, val terminals: Boolean, val devices: Boolean, val levers: Boolean) {
        All("All", true, true, true),
        TermsAndLevers("Terms & Levers", true, false, true),
        Terminals("Terminals", true, false, false),
        Devices("Devices", false, true, false),
        Levers("Levers", false, false, true);

        override fun toString() = displayName
    }

    private enum class Style(private val displayName: String, val box: Boolean, val text: Boolean, val beacon: Boolean) {
        Full("Box, Text & Beacon", true, true, true),
        BoxText("Box & Text", true, true, false),
        Box("Box", true, false, false),
        Text("Text", false, true, false);

        override fun toString() = displayName
    }

    private enum class Kind(val label: String?) {
        Terminal("Terminal"), Device("Device"), Lever("Lever"), Other(null);

        val shown get() = when (this) {
            Terminal -> show.terminals
            Device -> show.devices
            Lever -> show.levers
            Other -> false
        }

        companion object {
            fun of(name: String): Kind? = when (name) {
                "Inactive Terminal" -> Terminal
                "Inactive", "Inactive Device" -> Device
                "Not Activated" -> Lever
                else -> if (name.containsOneOf("Inactive", "Not Activated", "CLICK HERE", ignoreCase = true)) Other else null
            }
        }
    }

    private class Waypoint(val kind: Kind, val label: String, val box: AABB, val textPos: Vec3, val beaconPos: BlockPos)

    private val inactive = hashMapOf<Int, Waypoint>()
    private var firstInSection = false
    private var shouldRender = false
    private var isComplete = false
    private var lastCompleted = 0
    private var device = false
    private var terminals = 0
    private var gate = false
    private var section = 1
    private var levers = 0

    private val completedRegex = Regex("^(.{1,16}) (activated|completed) a (terminal|lever|device)! \\((\\d)/(\\d)\\)$")
    private val goldorRegex = Regex("^\\[BOSS] Goldor: Who dares trespass into my domain\\?$")
    private val coreOpeningRegex = Regex("^The Core entrance is opening!$")
    private val gateRegex = Regex("^The gate has been destroyed!$")

    init {
        on<EntityEvent.SetData> {
            if (DungeonUtils.getF7Phase() != M7Phases.P3) return@on
            val stand = entity as? ArmorStand ?: return@on
            val kind = Kind.of(stand.name.string)
            if (kind != null && hideDefault) stand.isCustomNameVisible = false

            kind?.let { waypointOf(stand, it) }?.let { inactive[stand.id] = it } ?: inactive.remove(stand.id)
        }

        on<EntityEvent.Remove> {
            inactive.remove(entity.id)
        }

        on<MessageEvent.Chat> {
            if (!DungeonUtils.inBoss) return@on

            when {
                completedRegex.matches(message) -> {
                    val it = completedRegex.find(message) ?: return@on
                    val completed = (it.groupValues[4].toIntOrNull() ?: 0).apply { if (this == 1) firstInSection = true }

                    if (completed == (it.groupValues[5].toIntOrNull() ?: 0)) {
                        if (gate) newSection() else isComplete = true
                        return@on
                    }

                    when (it.groupValues[3]) {
                        "lever" -> levers++
                        "terminal" -> terminals++
                        "device" -> if (!firstInSection || lastCompleted != completed) device = true
                    }
                    lastCompleted = completed
                }

                gateRegex.matches(message) -> {
                    gate = true
                    if (isComplete) newSection()
                }

                goldorRegex.matches(message) -> {
                    shouldRender = true
                    resetState()
                    section = 1
                }

                coreOpeningRegex.matches(message) -> {
                    inactive.clear()
                    shouldRender = false
                    resetState()
                }
            }
        }

        on<LevelEvent.Load> {
            inactive.clear()
            shouldRender = false
            resetState()
        }

        on<RenderExtractEvent> {
            if (inactive.isEmpty() || DungeonUtils.getF7Phase() != M7Phases.P3) return@on
            val eyes = mc.player?.eyePosition ?: return@on
            inactive.values.forEach { waypoint ->
                if (!waypoint.kind.shown) return@forEach
                if (distance > 0 && !waypoint.box.center.closerThan(eyes, distance.toDouble())) return@forEach
                if (style.box) drawStyledBox(waypoint.box, color, boxStyle, !throughWalls)
                if (style.text) drawText(waypoint.label, waypoint.textPos, 1.5f, true)
                if (style.beacon) drawBeaconBeam(waypoint.beaconPos, color)
            }
        }
    }

    private fun resetState() {
        firstInSection = false
        lastCompleted = 0
        isComplete = false
        device = false
        terminals = 0
        gate = false
        section = 1
        levers = 0
    }

    private fun newSection() {
        firstInSection = false
        isComplete = false
        device = false
        terminals = 0
        gate = false
        levers = 0
        section++
    }

    private fun waypointOf(stand: ArmorStand, kind: Kind): Waypoint? {
        val label = kind.label ?: return null
        val box = when (kind) {
            Kind.Terminal -> stand.boundingBox
            Kind.Device -> AABB.unitCubeFromLowerCorner(Vec3(stand.blockX.toDouble(), stand.y + 1.5, stand.blockZ.toDouble()))
            else -> AABB.unitCubeFromLowerCorner(stand.position().addVec(-0.5, 2.0, -0.5))
        }
        val textPos = when (kind) {
            Kind.Terminal -> stand.position().addVec(y = 2.0)
            Kind.Device -> Vec3(box.center.x, box.maxY, box.center.z)
            else -> Vec3(box.center.x, box.maxY + 1.0, box.center.z)
        }
        val beaconPos = if (kind == Kind.Device) stand.blockPosition().above(2) else stand.blockPosition()
        return Waypoint(kind, label, box, textPos, beaconPos)
    }
}
