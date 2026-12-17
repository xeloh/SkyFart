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
import kotlin.math.abs

/**
 * Command buttons in fixed places around and inside the inventory, edited on the inventory itself
 * ([InventoryButtonsScreen], `/sf buttons`) and saved in `config/skyfart/inventory_buttons.json`.
 *
 * Places are relative to the menu and everything is drawn in the menu's own space (`ContainerHooks`), so the buttons
 * follow Inventory Scale and the recipe book. What vanilla or SkyFart puts beside a menu moves out by [reserved]:
 * the potion effects (`EffectsInInventoryMixin`) and the Container Value panel.
 *
 * The idea and the places next to the menu are those of NotEnoughUpdates' inventory buttons (its places inside the
 * inventory are moved to fit today's inventory); the second ring and the corners are SkyFart's. The code was written
 * for SkyFart and uses no NotEnoughUpdates code or assets.
 */
object InventoryButtons : Module(
    name = "Inventory Buttons",
    category = Category.INVENTORY,
    description = "Buttons around your inventory that run commands. Pick their commands and icons with /sf buttons.",
) {
    private val editButtons by ActionSetting("Edit Buttons", desc = "Opens your inventory in button edit mode (also /sf buttons).") { InventoryButtonsScreen.open() }
    private val skyBlockOnly by BooleanSetting("SkyBlock Only", true, desc = "Only shows the buttons while you are on SkyBlock.")
    private val inChests by BooleanSetting("Show in Chests", false, desc = "Also shows the buttons around chests and other chest menus. The Container Value panel moves beside them.")

    const val SIZE = 18

    /** From one button to the next on the sides, and between the two rings. */
    private const val STEP = 20

    /** Height of the player inventory; in taller menus the lower places at the sides stay at the bottom end. */
    private const val INVENTORY_HEIGHT = 166

    const val MAX_COMMAND = 200

    /** Long enough for the texture value of a player head. */
    const val MAX_ICON = 600

    enum class Side(val title: String) { TOP("Top"), BOTTOM("Bottom"), LEFT("Left"), RIGHT("Right"), CORNER("Corner"), INSIDE("Inside") }

    /**
     * One place for a button, with what the player put there. [x] and [y] are from the menu's left and top edge, or from
     * its right edge with [fromRight] and from its bottom edge with [fromBottom].
     */
    class Slot(val side: Side, val index: Int, val x: Int, val y: Int, val fromRight: Boolean = false, val fromBottom: Boolean = false) {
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
     * @property icon a vanilla item id (`minecraft:bone`), a SkyBlock id (`HYPERION`) or a player head texture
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

    /** Every place. The first eight of each side touch the menu, the next eight are the second ring. */
    val slots: List<Slot> = buildList {
        for (i in 0 until 16) {
            val along = 4 + 21 * (i % 8)
            val out = STEP * (i / 8)
            add(Slot(Side.TOP, i, along, -19 - out))
            add(Slot(Side.BOTTOM, i, along, 2 + out, fromBottom = true))
            // The upper four hang from the menu's top edge and the lower four stand on its bottom edge, so in a tall
            // chest they stay at its ends. Around the inventory they are evenly spaced.
            val lower = i % 8 >= 4
            val down = 2 + STEP * (i % 8) - if (lower) INVENTORY_HEIGHT else 0
            add(Slot(Side.LEFT, i, -19 - out, down, fromBottom = lower))
            add(Slot(Side.RIGHT, i, 2 + out, down, fromRight = true, fromBottom = lower))
            // Four in each corner, continuing the columns at the sides and the rows above and below.
            val right = i % 2 == 1
            val bottom = i / 2 % 2 == 1
            val outX = STEP * (i / 4 % 2)
            val outY = STEP * (i / 8)
            add(Slot(Side.CORNER, i, if (right) 2 + outX else -19 - outX, if (bottom) 2 + outY else -19 - outY, right, bottom))
        }
        // Only in the player's inventory: around the player, on and around the crafting grid, and on its result.
        val inside = listOf(
            26 to 8, 57 to 8, 26 to 60, 57 to 60,
            97 to 17, 115 to 17, 97 to 35, 115 to 35, 153 to 27,
            134 to 5, 155 to 5, 129 to 63, 150 to 63,
        )
        inside.forEachIndexed { i, (x, y) -> add(Slot(Side.INSIDE, i, x, y)) }
    }.sortedWith(compareBy({ it.side }, { it.index }))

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
     * The item for an icon id: `minecraft:` ids are vanilla, others are SkyBlock ids first. A skin URL, texture hash
     * (also written `skull:<hash>`) or base64 value is a player head with that texture. Null if there is none.
     * The models of Hypixel's resource pack are only there on SkyBlock; elsewhere the vanilla item is shown.
     */
    fun iconFor(id: String): ItemStack? {
        if (id.isBlank()) return null
        CustomItems.skullValue(id.trim().removePrefix("skull:"))?.let { return CustomItems.head(it) }
        val look = if (':' in id) null else SkyBlockItems.find(id)
        if (look == null) return CustomItems.itemFor(id)?.let(::ItemStack)
        val stack = look.skull?.let(CustomItems::skullValue)?.let(CustomItems::head)
            ?: ItemStack(CustomItems.itemFor(look.type) ?: return null)
        look.color?.let { stack.set(DataComponents.DYED_COLOR, DyedItemColor(it)) }
        if (SkyBlockLocation.inSkyBlock) look.model?.let(Identifier::tryParse)?.let { stack.set(DataComponents.ITEM_MODEL, it) }
        return stack
    }

    // --- places

    /** The recipe book: its width, how far left of the middle it is put, and how far its tabs stick out. */
    private const val BOOK_WIDTH = 147
    private const val BOOK_OFFSET = 86
    private const val BOOK_TABS = 30

    /**
     * Runs [action] for every place on [screen], used or not, with its position. Places that do not fully fit on the
     * screen are left out. While the recipe book is open, the left side is on the other side of the book.
     */
    inline fun forEachPlace(screen: AbstractContainerScreen<*>, action: (slot: Slot, x: Int, y: Int) -> Unit) {
        val menu = screen as AbstractContainerScreenAccessor
        val leftSide = leftSideOf(screen)
        for (slot in slots) {
            if (slot.side == Side.INSIDE && screen !is InventoryScreen) continue
            val left = if (slot.side == Side.LEFT) leftSide else menu.skyfartLeftPos
            val x = left + slot.x + if (slot.fromRight) menu.skyfartImageWidth else 0
            val y = menu.skyfartTopPos + slot.y + if (slot.fromBottom) menu.skyfartImageHeight else 0
            if (x < 0 || y < 0 || x + SIZE > screen.width || y + SIZE > screen.height) continue
            action(slot, x, y)
        }
    }

    /** What the places on the left are beside: the menu, or the tabs of the open recipe book. */
    fun leftSideOf(screen: AbstractContainerScreen<*>): Int =
        if (isBookOpen(screen)) (screen.width - BOOK_WIDTH) / 2 - BOOK_OFFSET - BOOK_TABS
        else (screen as AbstractContainerScreenAccessor).skyfartLeftPos

    private fun isBookOpen(screen: AbstractContainerScreen<*>): Boolean =
        (screen as? AbstractRecipeBookScreenAccessor)?.skyfartRecipeBook?.isVisible == true

    private fun isShownOn(screen: AbstractContainerScreen<*>): Boolean {
        if (!enabled || screen is InventoryButtonsScreen || (skyBlockOnly && !SkyBlockLocation.inSkyBlock)) return false
        return when (screen) {
            is InventoryScreen -> true
            is ContainerScreen -> inChests && !StorageOverlay.isShown(screen)
            else -> false
        }
    }

    /** Runs [action] for every button shown on [screen], with its position. */
    private inline fun forEachShown(screen: AbstractContainerScreen<*>, action: (slot: Slot, x: Int, y: Int) -> Unit) {
        if (!isShownOn(screen)) return
        // On a narrow window the open recipe book covers the whole inventory.
        if (isBookOpen(screen) && (screen as AbstractRecipeBookScreenAccessor).isSkyfartTooNarrow) return
        val height = (screen as AbstractContainerScreenAccessor).skyfartImageHeight
        forEachPlace(screen) { slot, x, y ->
            if (slot.isShown && !isCovered(slot, height)) action(slot, x, y)
        }
    }

    /** In a chest with one or two rows the lower places at the sides reach into the upper ones, which then win. */
    private fun isCovered(slot: Slot, height: Int): Boolean {
        if (height >= INVENTORY_HEIGHT || !slot.fromBottom || (slot.side != Side.LEFT && slot.side != Side.RIGHT)) return false
        val y = height + slot.y
        return slots.any { it.side == slot.side && it.x == slot.x && !it.fromBottom && it.isShown && abs(it.y - y) < SIZE }
    }

    /** Width the buttons take up on [side] of [screen], for things that are drawn beside the menu. */
    @JvmStatic
    fun reserved(screen: AbstractContainerScreen<*>, side: Side): Int {
        val menu = screen as AbstractContainerScreenAccessor
        val left = menu.skyfartLeftPos
        val right = left + menu.skyfartImageWidth
        var room = 0
        val measure = { x: Int -> room = maxOf(room, if (side == Side.LEFT) left - x else x + SIZE - right) }
        if (screen is InventoryButtonsScreen) forEachPlace(screen) { _, x, _ -> measure(x) }
        else forEachShown(screen) { _, x, _ -> measure(x) }
        return room
    }

    /** Whether the "Crafting" title has to go because a button is on it. */
    @JvmStatic
    fun coversTitle(screen: AbstractContainerScreen<*>): Boolean {
        if (screen is InventoryButtonsScreen) return true
        forEachShown(screen) { slot, _, _ -> if (slot.side == Side.INSIDE && slot.x == TITLE_PLACE && slot.y < 10) return true }
        return false
    }

    private const val TITLE_PLACE = 134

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
     * shows while [highlighted]). Also used by [InventoryButtonsScreen].
     */
    fun drawButton(graphics: GuiGraphicsExtractor, slot: Slot, x: Int, y: Int, outline: Color, highlighted: Boolean) {
        if (!slot.config.borderless) graphics.roundedRectOutlined(x, y, x + SIZE, y + SIZE, background.rgba, outline.rgba, 1f, 3f)
        else if (highlighted) graphics.roundedRect(x, y, x + SIZE, y + SIZE, highlight.rgba, 3f)
        val stack = slot.stack
        if (!stack.isEmpty) graphics.item(stack, x + 1, y + 1)
        else graphics.text(mc.font, "?", x + (SIZE - mc.font.width("?")) / 2 + 1, y + 5, Colors.WHITE.rgba, false)
    }

    private val background = Color(26, 26, 26, 0.94f)
    val border = Color(74, 74, 74)
    private val highlight = Color(255, 255, 255, 0.25f)

    /** Returns true if the click was on a button, and so does not reach the menu. */
    fun onClick(screen: AbstractContainerScreen<*>, event: MouseButtonEvent): Boolean {
        pressed = null
        forEachShown(screen) { slot, x, y ->
            if (!isOver(x, y, event.x(), event.y())) return@forEachShown
            pressed = event.button()
            // With an item on the cursor the click does nothing: opening another menu could lose track of it.
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && screen.menu.carried.isEmpty) run(slot.config.command)
            return true
        }
        return false
    }

    fun onRelease(event: MouseButtonEvent): Boolean {
        if (pressed != event.button()) return false
        pressed = null
        return true
    }

    internal fun run(command: String) {
        mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f))
        mc.player?.connection?.sendCommand(command)
    }

    fun isOver(x: Int, y: Int, mouseX: Double, mouseY: Double): Boolean =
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
