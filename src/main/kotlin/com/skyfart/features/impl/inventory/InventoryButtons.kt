package com.skyfart.features.impl.inventory

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.customize.CustomItems
import com.skyfart.features.impl.customize.SkyBlockItems
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.mixin.AbstractRecipeBookScreenAccessor
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.roundedRectOutlined
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.DyedItemColor
import java.io.File

/**
 * Command buttons in fixed places around the inventory, edited in [InventoryButtonsScreen] (`/sf buttons`) and saved
 * in `config/skyfart/inventory_buttons.json`.
 *
 * Places are relative to the menu and everything is drawn in the menu's own space (`ContainerHooks`), so the buttons
 * follow Inventory Scale and the recipe book. What vanilla or SkyFart puts beside a menu moves out by [reserved]:
 * the potion effects (`EffectsInInventoryMixin`) and the Container Value panel.
 *
 * The idea comes from NotEnoughUpdates' inventory buttons; no NotEnoughUpdates code or assets are used.
 */
object InventoryButtons : Module(
    name = "Inventory Buttons",
    category = Category.INVENTORY,
    description = "Buttons around your inventory that run commands. Pick their commands and icons with /sf buttons.",
) {
    private val editButtons by ActionSetting("Edit Buttons", desc = "Opens the button editor (also /sf buttons).") { InventoryButtonsScreen.open() }
    private val skyBlockOnly by BooleanSetting("SkyBlock Only", true, desc = "Only shows the buttons while you are on SkyBlock.")
    private val inChests by BooleanSetting("Show in Chests", false, desc = "Also shows the buttons around chests and other chest menus. The Container Value panel moves beside them.")

    const val SIZE = 20
    private const val GAP = 2
    private const val STEP = SIZE + GAP

    const val MAX_COMMAND = 200

    enum class Side(val title: String, val count: Int) { TOP("Top", 8), BOTTOM("Bottom", 8), LEFT("Left", 7), RIGHT("Right", 7) }

    /** One place for a button, with what the player put there. */
    class Slot(val side: Side, val index: Int) {
        val id = "${side.name.lowercase()}_${index + 1}"
        val title = "${side.title} ${index + 1}"

        var enabled = false
        /** Without the slash. */
        var command = ""
        /** A vanilla item id (`minecraft:bone`) or a SkyBlock id (`HYPERION`). */
        var icon = ""
        /** Shown when hovered, instead of the command. */
        var label = ""

        val isShown: Boolean get() = enabled && command.isNotEmpty()

        private var builtFrom: Pair<String, Boolean>? = null
        private var built: ItemStack = ItemStack.EMPTY

        /** The icon to draw; empty if [icon] names no item. */
        val stack: ItemStack
            get() {
                val key = icon to SkyBlockLocation.inSkyBlock
                if (key != builtFrom) {
                    builtFrom = key
                    built = iconFor(icon) ?: ItemStack.EMPTY
                }
                return built
            }

        fun set(preset: Preset?) {
            enabled = preset != null
            command = preset?.command.orEmpty()
            icon = preset?.icon.orEmpty()
            label = preset?.label.orEmpty()
        }
    }

    class Preset(val command: String, icon: String, val label: String) {
        val icon = "minecraft:$icon"
    }

    val slots: List<Slot> = Side.entries.flatMap { side -> List(side.count) { Slot(side, it) } }

    // --- presets

    private val MENUS = listOf(
        Preset("sbmenu", "nether_star", "SkyBlock Menu"),
        Preset("pets", "bone", "Pets"),
        Preset("wardrobe", "leather_chestplate", "Wardrobe"),
        Preset("equipment", "golden_chestplate", "Equipment"),
        Preset("storage", "ender_chest", "Storage"),
        Preset("craft", "crafting_table", "Crafting Table"),
        Preset("bz", "gold_ingot", "Bazaar"),
        Preset("ah", "golden_horse_armor", "Auction House"),
    )
    private val WARPS = listOf(
        Preset("hub", "grass_block", "Hub"),
        Preset("is", "oak_sapling", "Private Island"),
        Preset("warp garden", "wheat", "Garden"),
        Preset("warp dungeon_hub", "wither_skeleton_skull", "Dungeon Hub"),
        Preset("warp forge", "blast_furnace", "Forge"),
        Preset("warp crystals", "amethyst_shard", "Crystal Hollows"),
        Preset("warp nether", "netherrack", "Crimson Isle"),
        Preset("warp end", "end_stone", "The End"),
    )
    private val PROFILE = listOf(
        Preset("pv", "player_head", "Profile Viewer"),
        Preset("skills", "diamond_sword", "Skills"),
        Preset("collection", "painting", "Collections"),
    )
    private val EXTRAS = listOf(
        Preset("sacks", "bundle", "Sacks"),
        Preset("calendar", "clock", "Calendar"),
        Preset("trades", "emerald", "Trades"),
    )

    /** Whole layouts, by name. The first one is the default. */
    val PRESETS: Map<String, Map<Side, List<Preset>>> = linkedMapOf(
        "Default" to mapOf(Side.TOP to MENUS, Side.BOTTOM to WARPS, Side.LEFT to PROFILE, Side.RIGHT to EXTRAS),
        "Menus" to mapOf(Side.TOP to MENUS),
        "Warps" to mapOf(Side.BOTTOM to WARPS),
        "Empty" to emptyMap(),
    )

    fun defaultFor(slot: Slot): Preset? = PRESETS.values.first()[slot.side]?.getOrNull(slot.index)

    fun applyPreset(name: String) {
        val layout = PRESETS.getValue(name)
        for (slot in slots) slot.set(layout[slot.side]?.getOrNull(slot.index))
        save()
    }

    // --- icons

    /**
     * The item for an icon id: `minecraft:` ids are vanilla, others are SkyBlock ids first. Null if there is none.
     * The models of Hypixel's resource pack are only there on SkyBlock; elsewhere the vanilla item is shown.
     */
    fun iconFor(id: String): ItemStack? {
        if (id.isBlank()) return null
        val look = if (':' in id) null else SkyBlockItems.find(id)
        if (look == null) return CustomItems.itemFor(id)?.let(::ItemStack)
        val stack = look.skull?.let(CustomItems::skullValue)?.let(CustomItems::head)
            ?: ItemStack(CustomItems.itemFor(look.type) ?: return null)
        look.color?.let { stack.set(DataComponents.DYED_COLOR, DyedItemColor(it)) }
        if (SkyBlockLocation.inSkyBlock) look.model?.let(Identifier::tryParse)?.let { stack.set(DataComponents.ITEM_MODEL, it) }
        return stack
    }

    // --- places

    /** Left edge of [slot]'s button for a menu at [left] that is [width] wide. Each row is centered on its side. */
    fun xOf(slot: Slot, left: Int, width: Int): Int = when (slot.side) {
        Side.LEFT -> left - STEP
        Side.RIGHT -> left + width + GAP
        else -> left + (width - (slot.side.count * STEP - GAP)) / 2 + slot.index * STEP
    }

    fun yOf(slot: Slot, top: Int, height: Int): Int = when (slot.side) {
        Side.TOP -> top - STEP
        Side.BOTTOM -> top + height + GAP
        else -> top + (height - (slot.side.count * STEP - GAP)) / 2 + slot.index * STEP
    }

    private fun isShownOn(screen: AbstractContainerScreen<*>): Boolean {
        if (!enabled || (skyBlockOnly && !SkyBlockLocation.inSkyBlock)) return false
        return when (screen) {
            is InventoryScreen -> true
            is ContainerScreen -> inChests && !StorageOverlay.isShown(screen)
            else -> false
        }
    }

    /** Runs [action] for every button shown on [screen], with its position. Buttons that do not fully fit are left out. */
    private inline fun forEachShown(screen: AbstractContainerScreen<*>, action: (slot: Slot, x: Int, y: Int) -> Unit) {
        if (!isShownOn(screen)) return
        // The recipe book takes the left side; on a narrow window it covers the whole inventory.
        val bookOpen = (screen as? AbstractRecipeBookScreenAccessor)?.skyfartRecipeBook?.isVisible == true
        if (bookOpen && (screen as AbstractRecipeBookScreenAccessor).isSkyfartTooNarrow) return
        val menu = screen as AbstractContainerScreenAccessor
        for (slot in slots) {
            if (!slot.isShown || (bookOpen && slot.side == Side.LEFT)) continue
            val x = xOf(slot, menu.skyfartLeftPos, menu.skyfartImageWidth)
            val y = yOf(slot, menu.skyfartTopPos, menu.skyfartImageHeight)
            if (x < 0 || y < 0 || x + SIZE > screen.width || y + SIZE > screen.height) continue
            action(slot, x, y)
        }
    }

    /** Width the buttons take up on [side] of [screen], for things that are drawn beside the menu. */
    @JvmStatic
    fun reserved(screen: AbstractContainerScreen<*>, side: Side): Int {
        forEachShown(screen) { slot, _, _ -> if (slot.side == side) return STEP }
        return 0
    }

    // --- in the menu

    /** The mouse button whose press was used by a button; its release must not reach the menu, which would drop a held item. */
    private var pressed: Int? = null

    fun draw(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        forEachShown(screen) { slot, x, y ->
            val hovered = isOver(x, y, mouseX.toDouble(), mouseY.toDouble())
            drawButton(graphics, slot, x, y, if (hovered) Colors.WHITE else border)
            if (hovered) {
                val lines = if (slot.label.isEmpty()) listOf("§f/${slot.command}") else listOf("§f${slot.label}", "§7/${slot.command}")
                graphics.setComponentTooltipForNextFrame(mc.font, lines.map(Component::literal), mouseX, mouseY)
            }
        }
    }

    /** A charcoal button with [slot]'s icon, or a question mark if it has none. Also used by the editor. */
    fun drawButton(graphics: GuiGraphicsExtractor, slot: Slot, x: Int, y: Int, outline: Color) {
        graphics.roundedRectOutlined(x, y, x + SIZE, y + SIZE, background.rgba, outline.rgba, 1f, 4f)
        val stack = slot.stack
        if (!stack.isEmpty) graphics.item(stack, x + 2, y + 2)
        else graphics.text(mc.font, "?", x + (SIZE - mc.font.width("?")) / 2 + 1, y + 6, Colors.WHITE.rgba, false)
    }

    private val background = Color(26, 26, 26, 0.94f)
    private val border = Color(74, 74, 74)

    /** Returns true if the click was on a button, and so does not reach the menu. */
    fun onClick(screen: AbstractContainerScreen<*>, event: MouseButtonEvent): Boolean {
        pressed = null
        forEachShown(screen) { slot, x, y ->
            if (!isOver(x, y, event.x(), event.y())) return@forEachShown
            pressed = event.button()
            // With an item on the cursor the click does nothing: opening another menu could lose track of it.
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && screen.menu.carried.isEmpty) run(slot)
            return true
        }
        return false
    }

    fun onRelease(event: MouseButtonEvent): Boolean {
        if (pressed != event.button()) return false
        pressed = null
        return true
    }

    private fun run(slot: Slot) {
        mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f))
        mc.player?.connection?.sendCommand(slot.command)
    }

    private fun isOver(x: Int, y: Int, mouseX: Double, mouseY: Double): Boolean =
        mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE

    /** What a player types as a command, without the slash and extra spaces. */
    fun cleanCommand(text: String): String = text.trim().trimStart('/').trim()

    // --- saving

    private val file = File(SkyFart.configDir, "inventory_buttons.json")
    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    init {
        load()
    }

    private fun load() {
        for (slot in slots) slot.set(defaultFor(slot))
        if (!file.exists()) return
        runCatching {
            val buttons = gson.fromJson(file.readText(), JsonObject::class.java).getAsJsonObject("buttons")
            for (slot in slots) {
                val saved = buttons.getAsJsonObject(slot.id) ?: continue
                slot.enabled = saved.get("enabled")?.asBoolean ?: false
                slot.command = cleanCommand(saved.get("command")?.asString.orEmpty())
                slot.icon = saved.get("icon")?.asString.orEmpty()
                slot.label = saved.get("label")?.asString.orEmpty()
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val buttons = JsonObject()
            for (slot in slots) buttons.add(slot.id, JsonObject().apply {
                addProperty("enabled", slot.enabled)
                addProperty("command", if (slot.command.isEmpty()) "" else "/${slot.command}")
                addProperty("icon", slot.icon)
                addProperty("label", slot.label)
            })
            file.writeText(gson.toJson(JsonObject().apply { add("buttons", buttons) }))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
