package com.skyfart.features.impl.dungeon

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.DropdownSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.CheckmarkUpdateEvent
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.RoomEnterEvent
import com.skyfart.events.SecretPickupEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.features.impl.dungeon.map.tile.DungeonRoom
import com.skyfart.features.impl.dungeon.map.tile.MapCheckmark
import com.skyfart.utils.Color
import com.skyfart.utils.getBlockBounds
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB

/**
 * Shows where the secrets of the current room are. The box is the real shape of the chest, lever or skull, which is
 * the hitbox you have to hit; it is only drawn, the hitbox itself stays Minecraft's.
 *
 * The idea, the categories and the coordinates (assets/skyfart/secrets.json, from its rooms-modern.json) come from
 * LayBalt-QOL (The Unlicense).
 */
object SecretHitboxes : Module(
    name = "Secret Waypoints",
    category = Category.DUNGEONS,
    description = "Shows every secret of the room you are in and the exact hitbox to click. Found ones disappear."
) {
    private val style by SelectorSetting("Style", BoxStyle.FILLED_OUTLINE, desc = "How the boxes are drawn.")
    private val throughWalls get() = optional("Through Walls")
    private val realHitbox by BooleanSetting("Real Hitbox", true, desc = "Uses the block's own shape instead of a full block.")
    private val names by BooleanSetting("Names", true, desc = "Writes the kind of secret over the box.")

    private val types by DropdownSetting("Secret Types", desc = "Which secrets to show and their colors.")

    private enum class Type(val key: String, val label: String, color: Color, val reach: Double) {
        CHEST("chest", "Chest", Color(2, 213, 250, 0.6f), 0.0),
        ITEM("item", "Item", Color(80, 120, 255, 0.6f), 5.0),
        BAT("bat", "Bat", Color(170, 100, 40, 0.6f), 10.0),
        ESSENCE("wither", "Wither Essence", Color(170, 80, 255, 0.6f), 0.0),
        KEY("redstoneKey", "Redstone Key", Color(255, 60, 60, 0.6f), 0.0),
        LEVER("lever", "Lever", Color(250, 217, 2, 0.6f), 0.0);

        val show = +BooleanSetting(label, true, desc = "Shows this kind of secret.").withDependency { types }
        val color = +ColorSetting("$label Color", color, true, desc = "Color of the box.").withDependency { types && show.value }
    }

    private class Secret(val type: Type, val pos: BlockPos, var found: Boolean = false)

    private val data: Map<String, Map<String, List<List<Int>>>> by lazy {
        val stream = SecretHitboxes::class.java.getResourceAsStream("/assets/${SkyFart.MOD_ID}/secrets.json") ?: error("secrets.json is missing")
        stream.bufferedReader().use { Gson().fromJson(it, object : TypeToken<Map<String, Map<String, List<List<Int>>>>>() {}.type) }
    }

    /** Kept per room, so a room stays done when you come back to it. */
    private val rooms = HashMap<DungeonRoom, List<Secret>>()
    private var current: List<Secret> = emptyList()

    init {
        Type.entries // registers the settings of each type

        on<RoomEnterEvent> {
            current = room?.let { room -> rooms.getOrPut(room) { secretsOf(room) } } ?: emptyList()
        }

        on<LevelEvent.Load> {
            rooms.clear()
            current = emptyList()
        }

        on<CheckmarkUpdateEvent> {
            if (checkmark == MapCheckmark.GREEN) rooms[room]?.forEach { it.found = true }
        }

        on<SecretPickupEvent.Interact> { current.find { it.pos == blockPos }?.found = true }
        on<SecretPickupEvent.Item> { markNearest(Type.ITEM, entity.blockPosition()) }
        on<SecretPickupEvent.Bat> { markNearest(Type.BAT, BlockPos.containing(packet.x, packet.y, packet.z)) }

        on<RenderExtractEvent> {
            if (!DungeonUtils.inClear) return@on
            for (secret in current) {
                if (secret.found || !secret.type.show.value) continue
                val box = if (realHitbox && secret.type.reach == 0.0) secret.pos.getBlockBounds()?.move(secret.pos) ?: AABB(secret.pos) else AABB(secret.pos)
                drawStyledBox(box, secret.type.color.value, style, !throughWalls)
                if (names) drawText(secret.type.label, box.center.add(0.0, box.ysize / 2 + 0.4, 0.0), 1f, !throughWalls)
            }
        }
    }

    private fun markNearest(type: Type, pos: BlockPos) {
        current.filter { it.type == type && !it.found && it.pos.distSqr(pos) <= type.reach * type.reach }.minByOrNull { it.pos.distSqr(pos) }?.found = true
    }

    private fun secretsOf(room: DungeonRoom): List<Secret> {
        val secrets = data[room.data?.name ?: return emptyList()] ?: return emptyList()
        return Type.entries.flatMap { type ->
            secrets[type.key].orEmpty().map { (x, y, z) -> Secret(type, room.getRealCoords(BlockPos(x, y, z))) }
        }
    }
}
