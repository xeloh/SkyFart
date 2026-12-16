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
import com.skyfart.utils.render.roundedRect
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
 * The idea and the places (8 above, 8 below, the sides split between the top and bottom edge of tall menus) follow
 * NotEnoughUpdates' inventory buttons; no NotEnoughUpdates code or assets are used.
 */
object InventoryButtons : Module(
    name = "Inventory Buttons",
    category = Category.INVENTORY,
    description = "Buttons around your inventory that run commands. Pick their commands and icons with /sf buttons.",
) {
    private val editButtons by ActionSetting("Edit Buttons", desc = "Opens the button editor (also /sf buttons).") { InventoryButtonsScreen.open() }
    private val skyBlockOnly by BooleanSetting("SkyBlock Only", true, desc = "Only shows the buttons while you are on SkyBlock.")
    private val inChests by BooleanSetting("Show in Chests", false, desc = "Also shows the buttons around chests and other chest menus. The Container Value panel moves beside them.")

    const val SIZE = 18
    private const val GAP = 1

    /** Room a row of buttons takes up beside the menu. */
    const val EDGE = SIZE + GAP

    /** From one button to the next above and below the menu. */
    private const val STEP = 21

    /** Height of the player inventory; taller menus keep the same gaps at their top and bottom ends. */
    private const val INVENTORY_HEIGHT = 166

    const val MAX_COMMAND = 200

    enum class Side(val title: String, val count: Int) { TOP("Top", 8), BOTTOM("Bottom", 8), LEFT("Left", 7), RIGHT("Right", 7) }

    /** One place for a button, with what the player put there. */
    class Slot(val side: Side, val index: Int) {
        val id = "${side.name.lowercase()}_${index + 1}"
        val title = "${side.title} ${index + 1}"

        var config = Config.EMPTY

        val isEmpty: Boolean get() = config.command.isEmpty() && config.icon.isEmpty()
        val isShown: Boolean get() = config.enabled && config.command.isNotEmpty()

        private var builtFrom: Pair<String, Boolean>? = null
        private var built: ItemStack = ItemStack.EMPTY

        /** The icon to draw; empty if the icon id names no item. */
        val stack: ItemStack
            get() {
                val key = config.icon to SkyBlockLocation.inSkyBlock
                if (key != builtFrom) {
                    builtFrom = key
                    built = iconFor(config.icon) ?: ItemStack.EMPTY
                }
                return built
            }

        /** Puts [preset] here, or nothing. The background style stays. */
        fun set(preset: Preset?) {
            config = Config(preset != null, preset?.command.orEmpty(), preset?.icon.orEmpty(), preset?.label.orEmpty(), config.borderless)
        }
    }

    /**
     * What the player set for a button.
     *
     * @property command without the slash
     * @property icon a vanilla item id (`minecraft:bone`) or a SkyBlock id (`HYPERION`)
     * @property label shown when hovered, above the command
     * @property borderless only the icon, without the dark slot behind it
     */
    data class Config(val enabled: Boolean, val command: String, val icon: String, val label: String, val borderless: Boolean) {
        companion object {
            val EMPTY = Config(false, "", "", "", false)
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
    /** Null in the edition without the Profile Viewer, which has no `/pv`. */
    private val PROFILE_VIEWER: Preset? = Preset("pv", "player_head", "Profile Viewer")

    private val PROFILE = listOfNotNull(
        PROFILE_VIEWER,
        Preset("skills", "diamond_sword", "Skills"),
        Preset("collection", "painting", "Collections"),
    )
    private val EXTRAS = listOf(
        Preset("sacks", "bundle", "Sacks"),
        Preset("calendar", "clock", "Calendar"),
        Preset("trades", "emerald", "Trades"),
    )

    /** Everything the editor's picker offers. */
    val PICKS: List<Preset> = MENUS + PROFILE + EXTRAS + listOf(
        Preset("accessorybag", "heart_of_the_sea", "Accessory Bag"),
        Preset("hotm", "iron_pickaxe", "Heart of the Mountain"),
        Preset("bestiary", "writable_book", "Bestiary"),
        Preset("quiver", "arrow", "Quiver"),
        Preset("potionbag", "potion", "Potion Bag"),
        Preset("fishingbag", "cod", "Fishing Bag"),
        Preset("bank", "gold_block", "Bank"),
        Preset("anvil", "anvil", "Anvil"),
        Preset("etable", "enchanting_table", "Enchanting Table"),
    ) + WARPS + listOf(
        Preset("warp cn", "amethyst_cluster", "Crystal Nucleus"),
        Preset("warp mines", "iron_ore", "Dwarven Mines"),
        Preset("warp deep", "redstone_ore", "Deep Caverns"),
        Preset("warp gold", "gold_ore", "Gold Mine"),
        Preset("warp park", "jungle_sapling", "The Park"),
        Preset("warp spider", "cobweb", "Spider's Den"),
        Preset("warp museum", "item_frame", "Museum"),
        Preset("warp da", "ender_eye", "Dark Auction"),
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

    /** Trades the contents of two places; with an empty one this moves the button. */
    fun swap(first: Slot, second: Slot) {
        first.config = second.config.also { second.config = first.config }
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

    /** Left edge of [slot]'s button for a menu at [left] that is [width] wide. */
    fun xOf(slot: Slot, left: Int, width: Int): Int = when (slot.side) {
        Side.LEFT -> left - EDGE
        Side.RIGHT -> left + width + GAP
        else -> left + (width - (slot.side.count - 1) * STEP - SIZE) / 2 + slot.index * STEP
    }

    /**
     * Top edge of [slot]'s button for a menu at [top] that is [height] high. On the sides, the upper four hang from
     * the menu's top edge and the rest stand on its bottom edge, level with the corners.
     */
    fun yOf(slot: Slot, top: Int, height: Int): Int = when (slot.side) {
        Side.TOP -> top - EDGE
        Side.BOTTOM -> top + height + GAP
        else -> {
            val last = slot.side.count - 1
            // In the spacing of the inventory, or closer together in a chest that is lower than it.
            val step = (minOf(height, INVENTORY_HEIGHT) - 4 - SIZE) / last
            if (slot.index <= last / 2) top + 2 + slot.index * step else top + height - 2 - SIZE - (last - slot.index) * step
        }
    }

    /** The place at [x], [y] around a [width] x [height] menu whose corner is at 0, 0. */
    fun slotAt(x: Double, y: Double, width: Int, height: Int): Slot? =
        slots.firstOrNull { isOver(xOf(it, 0, width), yOf(it, 0, height), x, y) }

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
        forEachShown(screen) { slot, _, _ -> if (slot.side == side) return EDGE }
        return 0
    }

    // --- in the menu

    /** The mouse button whose press was used by a button; its release must not reach the menu, which would drop a held item. */
    private var pressed: Int? = null

    fun draw(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        forEachShown(screen) { slot, x, y ->
            val hovered = isOver(x, y, mouseX.toDouble(), mouseY.toDouble())
            drawButton(graphics, slot, x, y, if (hovered) Colors.WHITE else border, hovered)
            if (hovered) {
                val command = "/${slot.config.command}"
                val label = slot.config.label
                val lines = if (label.isEmpty()) listOf("§f$command") else listOf("§f$label", "§7$command")
                graphics.setComponentTooltipForNextFrame(mc.font, lines.map(Component::literal), mouseX, mouseY)
            }
        }
    }

    /**
     * [slot]'s icon, or a question mark if it has none, on a charcoal slot or on its own (then only a faint square
     * shows while [highlighted]). Also used by the editor.
     */
    fun drawButton(graphics: GuiGraphicsExtractor, slot: Slot, x: Int, y: Int, outline: Color, highlighted: Boolean) {
        if (!slot.config.borderless) graphics.roundedRectOutlined(x, y, x + SIZE, y + SIZE, background.rgba, outline.rgba, 1f, 3f)
        else if (highlighted) graphics.roundedRect(x, y, x + SIZE, y + SIZE, highlight.rgba, 3f)
        val stack = slot.stack
        if (!stack.isEmpty) graphics.item(stack, x + 1, y + 1)
        else graphics.text(mc.font, "?", x + (SIZE - mc.font.width("?")) / 2 + 1, y + 5, Colors.WHITE.rgba, false)
    }

    private val background = Color(26, 26, 26, 0.94f)
    private val border = Color(74, 74, 74)
    private val highlight = Color(255, 255, 255, 0.25f)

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
        mc.player?.connection?.sendCommand(slot.config.command)
    }

    private fun isOver(x: Int, y: Int, mouseX: Double, mouseY: Double): Boolean =
        mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE

    /** What a player types as a command, without the slash: `wardrobe` and `/wardrobe` are the same. */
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
                slot.config = Config(
                    enabled = saved.get("enabled")?.asBoolean ?: false,
                    command = cleanCommand(saved.get("command")?.asString.orEmpty()),
                    icon = saved.get("icon")?.asString.orEmpty(),
                    label = saved.get("label")?.asString.orEmpty(),
                    borderless = saved.get("borderless")?.asBoolean ?: false,
                )
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val buttons = JsonObject()
            for (slot in slots) buttons.add(slot.id, JsonObject().apply {
                val config = slot.config
                addProperty("enabled", config.enabled)
                addProperty("command", if (config.command.isEmpty()) "" else "/${config.command}")
                addProperty("icon", config.icon)
                addProperty("label", config.label)
                addProperty("borderless", config.borderless)
            })
            file.writeText(gson.toJson(JsonObject().apply { add("buttons", buttons) }))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
