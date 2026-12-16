package com.skyfart.features.impl.inventory

import androidx.compose.runtime.*
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.customize.Completer
import com.skyfart.features.impl.customize.CustomItems
import com.skyfart.features.impl.customize.SkyBlockItems
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Overlay
import com.skyfart.ui.compose.Pointer
import com.skyfart.ui.compose.Row
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.pointerInput
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.hollowFill
import com.skyfart.utils.render.roundedRectOutlined
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import kotlin.math.abs

/**
 * The Inventory Buttons editor (`/sf buttons`): a drawn inventory in the middle with every button place around it,
 * exactly where it is in game; the selected button's settings on the left and ready-made buttons on the right. Clicking
 * a place selects it, dragging a button onto another place swaps the two, right-clicking turns one on or off.
 * Written for SkyFart.
 */
object InventoryButtonsScreen : SkyFartScreen(Component.literal("Inventory Buttons")) {

    /** Size of the player inventory, which the buttons are arranged around. */
    private const val MENU_WIDTH = 176
    private const val MENU_HEIGHT = 166

    private const val PAD = MenuParts.PAD
    private const val MARGIN = InventoryButtons.EDGE + 6
    private const val BOARD = MENU_WIDTH + MARGIN * 2
    private const val SIDE = 172
    private const val INNER = SIDE - PAD * 2
    private const val WIDTH = BOARD + SIDE * 2
    private const val BODY = MENU_HEIGHT + MARGIN * 2
    private const val LAYOUT_ROW = 24
    private const val STATUS = 14
    private const val HEIGHT = MenuParts.HEADER + MenuParts.MODULE_ROW + BODY + LAYOUT_ROW + STATUS + MenuParts.FOOTER

    private const val FIELD = 16
    private const val PICK = 22
    private const val CELL = 18

    /** How far the mouse moves before a press becomes a drag. */
    private const val DRAG_DISTANCE = 3

    private var selected by mutableStateOf<InventoryButtons.Slot?>(null)
    private var dragged by mutableStateOf<InventoryButtons.Slot?>(null)

    /** Where the left button went down on a place; null for other buttons. */
    private var pressedAt: Pair<Double, Double>? = null

    private var commandText by mutableStateOf("")
    private var iconText by mutableStateOf("")
    private var labelText by mutableStateOf("")
    private var search by mutableStateOf("")
    private var status by mutableStateOf("")

    /** Bumped when the text boxes have to be filled again from the slot. */
    private var loaded by mutableIntStateOf(0)

    /** The layout clicked once; a second click replaces every button with it. */
    private var armedLayout by mutableStateOf<String?>(null)

    private val itemIds: List<String> by lazy { BuiltInRegistries.ITEM.keySet().map { it.toString() }.filter { it != "minecraft:air" }.sorted() }
    private val iconCompleter = Completer { typed -> if (':' in typed) itemIds else SkyBlockItems.ids + itemIds }
    private val commands = InventoryButtons.PICKS.map { it.command }.sorted()
    private val commandCompleter = Completer { typed -> if (typed.startsWith("/")) commands.map { "/$it" } else commands }

    private val pickIcons: Map<InventoryButtons.Preset, ItemStack> by lazy {
        InventoryButtons.PICKS.associateWith { pick -> CustomItems.itemFor(pick.icon)?.let(::ItemStack) ?: ItemStack.EMPTY }
    }

    private val idle = Color(74, 74, 74)
    private val off = Color(46, 46, 46)
    private val shade = Color(26, 26, 26, 0.7f)
    private val window = Color(33, 33, 33)
    private val well = Color(20, 20, 20)
    private val figure = Color(62, 62, 62)

    fun open() = SkyFart.openScreen(this)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Inventory Buttons", WIDTH)
                MenuParts.ModuleSwitch(InventoryButtons, WIDTH)
                Row {
                    Box {
                        val slot = selected
                        if (slot == null) Help() else key(slot.id, loaded) { SlotEditor(slot) }
                    }.size(SIDE, BODY)
                    Board()
                    Picker()
                }.background(0f) { GuiTheme.background.rgba }
                Layouts()
                Box().size(WIDTH, STATUS).background(0f) { GuiTheme.background.rgba }.drawBehind { graphics ->
                    val text = status.ifEmpty { "§8Click: edit  ·  Drag: move or swap  ·  Right-click: on or off" }
                    graphics.textCentered(ellipsized(text, WIDTH - PAD * 2), x, y, right, bottom, GuiTheme.disabledText.rgba)
                }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - HEIGHT) / 2 })
                .dropShadow()
        }
    }

    // --- middle: the inventory

    @Composable
    private fun Board() {
        Box {
            Box().size(MENU_WIDTH, MENU_HEIGHT).at(MARGIN, MARGIN).drawBehind { graphics -> drawInventory(graphics, x, y) }
            for (slot in InventoryButtons.slots) key(slot.id) { Place(slot) }
        }.size(BOARD, BODY).drawBehind {
            val held = dragged ?: return@drawBehind
            Overlay.defer { overlay ->
                overlay.nextStratum()
                val half = InventoryButtons.SIZE / 2
                InventoryButtons.drawButton(overlay, held, Pointer.x - half, Pointer.y - half, Colors.WHITE, true)
            }
        }
    }

    /** One place for a button, at its in-game position relative to the inventory. */
    @Composable
    private fun Place(slot: InventoryButtons.Slot) {
        val placeX = InventoryButtons.xOf(slot, MARGIN, MENU_WIDTH)
        val placeY = InventoryButtons.yOf(slot, MARGIN, MENU_HEIGHT)
        val tip = watch { tipFor(slot) }
        Box().size(InventoryButtons.SIZE, InventoryButtons.SIZE).at(placeX, placeY)
            .tooltip(tip, 300)
            .pointerInput(
                onDrag = { event ->
                    val start = pressedAt
                    if (start != null && dragged == null && !slot.isEmpty &&
                        (abs(event.x() - start.first) > DRAG_DISTANCE || abs(event.y() - start.second) > DRAG_DISTANCE)
                    ) dragged = slot
                },
                onRelease = { event ->
                    val held = dragged
                    dragged = null
                    if (held != null) {
                        // The inventory's corner, from this place's own position.
                        val menuX = x - placeX + MARGIN
                        val menuY = y - placeY + MARGIN
                        drop(held, InventoryButtons.slotAt(event.x() - menuX, event.y() - menuY, MENU_WIDTH, MENU_HEIGHT))
                    } else if (pressedAt != null) select(slot)
                    pressedAt = null
                },
            ) { event ->
                dragged = null
                pressedAt = null
                when (event.button()) {
                    InputConstants.MOUSE_BUTTON_LEFT -> pressedAt = event.x() to event.y()
                    InputConstants.MOUSE_BUTTON_RIGHT -> toggle(slot)
                    else -> return@pointerInput false
                }
                true
            }
            .drawBehind { graphics ->
                val hovered = Pointer.isOver(x, y, width, height)
                val outline = when {
                    slot === selected || hovered -> Colors.WHITE
                    slot.isShown -> idle
                    else -> off
                }
                if (slot.isEmpty || slot === dragged) {
                    graphics.roundedRectOutlined(x, y, right, bottom, GuiTheme.background.rgba, outline.rgba, 1f, 3f)
                    if (slot.isEmpty) graphics.textCentered("+", x + 1, y, right, bottom, if (hovered) Colors.WHITE.rgba else idle.rgba)
                } else {
                    InventoryButtons.drawButton(graphics, slot, x, y, outline, hovered)
                    if (!slot.isShown) graphics.fill(x + 1, y + 1, right - 1, bottom - 1, shade.rgba)
                    // A button without a background still shows which one is being edited.
                    if (slot.config.borderless && slot === selected) graphics.hollowFill(x, y, width, height, 1, Colors.WHITE)
                }
            }
    }

    private fun tipFor(slot: InventoryButtons.Slot): String {
        val config = slot.config
        if (config.command.isEmpty() || dragged != null) return ""
        return listOfNotNull(
            config.label.ifEmpty { null },
            "§7/${config.command}",
            if (config.enabled) null else "§8off",
        ).joinToString("\n")
    }

    /** The player inventory, slot for slot where vanilla has them. */
    private fun drawInventory(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        graphics.roundedRectOutlined(x, y, x + MENU_WIDTH, y + MENU_HEIGHT, window.rgba, GuiTheme.accent.rgba, 1f, 4f)
        // As in vanilla's menu: the item's corner, one pixel inside the slot.
        fun slot(itemX: Int, itemY: Int, border: Int = 1) {
            val left = x + itemX - border
            val top = y + itemY - border
            val size = 16 + border * 2
            graphics.fill(left, top, left + size, top + size, figure.rgba)
            graphics.fill(left + 1, top + 1, left + size - 1, top + size - 1, well.rgba)
        }
        for (armor in 0..3) slot(8, 8 + armor * CELL)
        slot(77, 62)
        for (row in 0..1) for (column in 0..1) slot(98 + column * CELL, 18 + row * CELL)
        slot(154, 28, border = 3)
        for (row in 0..2) for (column in 0..8) slot(8 + column * CELL, 84 + row * CELL)
        for (column in 0..8) slot(8 + column * CELL, 142)

        graphics.text(mc.font, "Crafting", x + 97, y + 6, GuiTheme.disabledText.rgba, false)
        // The arrow between the crafting grid and its result.
        graphics.fill(x + 136, y + 35, x + 144, y + 37, figure.rgba)
        for (step in 0..3) graphics.fill(x + 144 + step, y + 32 + step, x + 145 + step, y + 40 - step, figure.rgba)

        // The player: head, body, arms and legs.
        graphics.fill(x + 26, y + 8, x + 75, y + 78, well.rgba)
        fun part(left: Int, top: Int, right: Int, bottom: Int) = graphics.fill(x + left, y + top, x + right, y + bottom, figure.rgba)
        part(44, 14, 58, 28)
        part(44, 29, 58, 50)
        part(36, 29, 43, 50)
        part(59, 29, 66, 50)
        part(44, 51, 50, 72)
        part(52, 51, 58, 72)
    }

    // --- left: the selected button

    private val help = listOf(
        "§lNo button selected", "", "Click a place around the", "inventory to edit it.", "",
        "Drag a button onto another", "place to move or swap it.", "", "Pick a ready-made button on", "the right to add it.",
    )

    @Composable
    private fun Help() {
        Box().size(SIDE, BODY).drawBehind { graphics ->
            help.forEachIndexed { index, line ->
                val color = if (index == 0) Colors.WHITE.rgba else GuiTheme.disabledText.rgba
                graphics.textCentered(line, x, y + 50 + index * 11, right, y + 61 + index * 11, color)
            }
        }
    }

    @Composable
    private fun SlotEditor(slot: InventoryButtons.Slot) {
        val on = watch { slot.config.enabled }
        val borderless = watch { slot.config.borderless }
        Box {
            Switch(on) { toggle(slot) }.at(SIDE - PAD - 24, 6)

            TextBox(
                commandText, { editCommand(slot, it) }, placeholder = "/wardrobe", maxLength = InventoryButtons.MAX_COMMAND,
                onTab = commandCompleter::next, suggestion = remember(commandText) { commandCompleter.rest(commandText) },
            ).size(INNER, FIELD).at(PAD, 40)

            TextBox(
                iconText, { editIcon(slot, it) }, placeholder = "Item ID", maxLength = 64,
                onTab = iconCompleter::next, suggestion = remember(iconText) { iconCompleter.rest(iconText) },
            ).size(INNER - 24, FIELD).at(PAD, 72)
            // The button as it looks in game.
            Box().size(InventoryButtons.SIZE, InventoryButtons.SIZE).at(SIDE - PAD - InventoryButtons.SIZE, 71)
                .drawBehind { graphics -> InventoryButtons.drawButton(graphics, slot, x, y, idle, false) }

            TextBox(labelText, { editLabel(slot, it) }, placeholder = "Shows the command if empty", maxLength = 48)
                .size(INNER, FIELD).at(PAD, 104)

            Button(if (borderless) "Transparent" else "Dark Slot", INNER - 64, FIELD) {
                slot.config = slot.config.copy(borderless = !slot.config.borderless)
                InventoryButtons.save()
            }.at(PAD, 136).tooltip("Dark Slot: the icon on a dark slot.\nTransparent: only the icon.")
            Button("Use for All", 60, FIELD) {
                for (other in InventoryButtons.slots) other.config = other.config.copy(borderless = slot.config.borderless)
                InventoryButtons.save()
                status = "§aEvery button uses this background now."
            }.at(SIDE - PAD - 60, 136)

            val third = (INNER - 8) / 3
            Button("Default", third, FIELD) {
                slot.set(InventoryButtons.defaultFor(slot))
                reload("§aBack to its default.")
            }.at(PAD, 178)
            Button("Clear", third, FIELD) {
                slot.set(null)
                reload("§aCleared.")
            }.at(PAD + third + 4, 178)
            Button("Done", third, FIELD) { select(null) }.at(PAD + (third + 4) * 2, 178)
        }.size(SIDE, BODY).drawBehind { graphics ->
            val textX = x + PAD
            fun label(text: String, top: Int) = graphics.textMiddle(text, textX, y + top, y + top + 12, GuiTheme.disabledText.rgba)
            graphics.textMiddle("§l${slot.title}", textX, y + 6, y + 22)
            label("Command §8(Tab completes)", 28)
            label("Icon §8(vanilla or SkyBlock ID)", 60)
            label("Tooltip §8(optional)", 92)
            label("Background", 124)
            val note = when {
                slot.config.command.isEmpty() -> "§7Enter a command to show it."
                iconText.isNotBlank() && iconText.trim() != slot.config.icon -> "§cNo item called \"${iconText.trim()}\"."
                !slot.config.enabled -> "§7Off: not shown in game."
                else -> "§aRuns §f/${slot.config.command}"
            }
            graphics.textMiddle(ellipsized(note, INNER), textX, y + 158, y + 172)
        }
    }

    // --- right: ready-made buttons

    @Composable
    private fun Picker() {
        val query = search.trim().removePrefix("/").lowercase()
        val matches = InventoryButtons.PICKS.filter { query in it.label.lowercase() || query in it.command }
        Box {
            MenuParts.Label("Quick Picks", INNER, "§8${matches.size}").at(PAD, 4)
            TextBox(search, { search = it }, placeholder = "Search", maxLength = 24).size(INNER, FIELD).at(PAD, 24)
            ScrollColumn(INNER, { BODY - 48 }) {
                for (pick in matches) key(pick.command) { Pick(pick) }
            }.at(PAD, 44)
        }.size(SIDE, BODY)
    }

    @Composable
    private fun Pick(pick: InventoryButtons.Preset) {
        Box().size(INNER, PICK).clickable { use(pick) }.drawBehind { graphics ->
            val used = selected?.config?.command == pick.command
            val fill = if (Pointer.isOver(x, y, width, height)) GuiTheme.surface else if (used) GuiTheme.enabledRow else GuiTheme.background
            graphics.roundedRectOutlined(x, y + 1, right, bottom - 1, fill.rgba, (if (used) Colors.WHITE else off).rgba, 1f, 4f)
            graphics.item(pickIcons.getValue(pick), x + 3, y + 3)
            graphics.textMiddle(ellipsized(pick.label, INNER - 28), x + 24, y + 2, y + 12)
            graphics.textMiddle(ellipsized("§8/${pick.command}", INNER - 28), x + 24, y + 11, y + 21, GuiTheme.disabledText.rgba)
        }
    }

    // --- bottom: whole layouts

    @Composable
    private fun Layouts() {
        val names = InventoryButtons.PRESETS.keys.toList()
        val buttonWidth = (BOARD - (names.size - 1) * 4) / names.size
        Box {
            names.forEachIndexed { index, name ->
                key(name) {
                    Button(if (armedLayout == name) "Sure?" else name, buttonWidth, FIELD) { clickLayout(name) }
                        .at(SIDE + index * (buttonWidth + 4), 4)
                }
            }
        }.size(WIDTH, LAYOUT_ROW).background(0f) { GuiTheme.background.rgba }.drawBehind { graphics ->
            graphics.fill(x + PAD, y, right - PAD, y + 1, GuiTheme.surface.rgba)
            val text = "Replace all with:"
            graphics.textMiddle(text, x + SIDE - 6 - mc.font.width(text), y + 4, y + 4 + FIELD, GuiTheme.disabledText.rgba)
        }
    }

    // --- editing

    private fun select(slot: InventoryButtons.Slot?) {
        selected = slot
        reload("")
    }

    private fun toggle(slot: InventoryButtons.Slot) {
        armedLayout = null
        val config = slot.config.copy(enabled = !slot.config.enabled)
        slot.config = config
        InventoryButtons.save()
        status = if (config.enabled && config.command.isEmpty()) "§7${slot.title} needs a command first." else ""
    }

    /** Ends a drag of [from]'s button over [target], which is null outside every place. */
    private fun drop(from: InventoryButtons.Slot, target: InventoryButtons.Slot?) {
        if (target == null || target === from) return
        val message = if (target.isEmpty) "§aMoved to ${target.title}." else "§aSwapped ${from.title} and ${target.title}."
        InventoryButtons.swap(from, target)
        selected = target
        reload(message)
    }

    /** Puts a ready-made button on the selected place, or on the first empty one. */
    private fun use(pick: InventoryButtons.Preset) {
        val slot = selected ?: InventoryButtons.slots.firstOrNull { it.isEmpty }
        if (slot == null) {
            status = "§7Every place is taken. Click the one to replace first."
            return
        }
        slot.set(pick)
        selected = slot
        reload("§a${pick.label} is on ${slot.title}.")
    }

    /** Typing the first command of an empty place also turns it on. */
    private fun editCommand(slot: InventoryButtons.Slot, text: String) {
        commandText = text
        val command = InventoryButtons.cleanCommand(text)
        val config = slot.config
        slot.config = config.copy(command = command, enabled = config.enabled || (config.command.isEmpty() && command.isNotEmpty()))
    }

    /** Unknown ids are not stored, so the button keeps its last icon while you type. */
    private fun editIcon(slot: InventoryButtons.Slot, text: String) {
        iconText = text
        val id = text.trim()
        if (id.isEmpty() || InventoryButtons.iconFor(id) != null) slot.config = slot.config.copy(icon = id)
    }

    private fun editLabel(slot: InventoryButtons.Slot, text: String) {
        labelText = text
        slot.config = slot.config.copy(label = text.trim())
    }

    private fun clickLayout(name: String) {
        if (armedLayout != name) {
            armedLayout = name
            status = "§7Click again to replace every button with the §f$name§7 layout."
            return
        }
        InventoryButtons.applyPreset(name)
        selected = null
        reload("§aApplied the $name layout.")
    }

    /** Fills the text boxes from the selected slot, and saves. */
    private fun reload(message: String) {
        val config = selected?.config ?: InventoryButtons.Config.EMPTY
        commandText = if (config.command.isEmpty()) "" else "/${config.command}"
        iconText = config.icon
        labelText = config.label
        armedLayout = null
        status = message
        loaded++
        InventoryButtons.save()
    }

    // --- screen

    override fun init() {
        super.init()
        dragged = null
        pressedAt = null
        // This menu is larger than others, so it is drawn smaller where it would not fit.
        val fit = minOf(width / (WIDTH + 12f), height / (HEIGHT + 12f))
        ui.scale = minOf(ClickGUIModule.clickGuiScale / mc.window.guiScale, fit)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    /** Also reached when another screen replaces this one. The config holds the module's own switch. */
    override fun removed() {
        InventoryButtons.config?.save()
        InventoryButtons.save()
        selected = null
        dragged = null
        armedLayout = null
        search = ""
        status = ""
        super.removed()
    }
}
