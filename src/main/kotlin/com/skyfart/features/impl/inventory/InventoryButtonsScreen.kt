package com.skyfart.features.impl.inventory

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.outlined
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.customize.Completer
import com.skyfart.features.impl.customize.SkyBlockItems
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Pointer
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component

/**
 * The Inventory Buttons editor (`/sf buttons`): a small inventory with every button place around it. Clicking a place
 * opens its settings inside the inventory; right-clicking turns it on or off. Changes are saved as they are made.
 */
object InventoryButtonsScreen : SkyFartScreen(Component.literal("Inventory Buttons")) {

    /** Size of the player inventory, which the buttons are arranged around. */
    private const val MENU_WIDTH = 176
    private const val MENU_HEIGHT = 166

    /** Room for one row of buttons on every side. */
    private const val EDGE = InventoryButtons.SIZE + 2
    private const val PAD = MenuParts.PAD
    private const val WIDTH = MENU_WIDTH + (EDGE + PAD) * 2
    private const val INNER = WIDTH - PAD * 2
    private const val BOARD = MENU_HEIGHT + EDGE * 2 + 8
    private const val PRESET_ROW = 22
    private const val STATUS = 14
    private const val HEIGHT = MenuParts.HEADER + MenuParts.MODULE_ROW + BOARD + MenuParts.LABEL + PRESET_ROW + STATUS + MenuParts.FOOTER

    private const val FIELD = 16
    private const val CELL = 18

    private var selected by mutableStateOf<InventoryButtons.Slot?>(null)

    private var commandText by mutableStateOf("")
    private var iconText by mutableStateOf("")
    private var labelText by mutableStateOf("")
    private var status by mutableStateOf("")

    /** Bumped when the text boxes have to be filled again from the slot. */
    private var loaded by mutableIntStateOf(0)

    /** The preset clicked once; a second click replaces the layout with it. */
    private var armedPreset by mutableStateOf<String?>(null)

    private val itemIds: List<String> by lazy { BuiltInRegistries.ITEM.keySet().map { it.toString() }.filter { it != "minecraft:air" }.sorted() }
    private val iconCompleter = Completer { typed -> if (':' in typed) itemIds else SkyBlockItems.ids + itemIds }

    private val idle = Color(74, 74, 74)
    private val off = Color(46, 46, 46)
    private val shade = Color(26, 26, 26, 0.7f)

    fun open() = SkyFart.openScreen(this)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Inventory Buttons", WIDTH)
                MenuParts.ModuleSwitch(InventoryButtons, WIDTH)
                Board()
                Presets()
                Box().size(WIDTH, STATUS).background(0f) { GuiTheme.background.rgba }.drawBehind { graphics ->
                    val text = status.ifEmpty { "§8Click a button to edit it, right-click to turn it on or off." }
                    graphics.textCentered(ellipsized(text, INNER), x, y, right, bottom, GuiTheme.disabledText.rgba)
                }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - HEIGHT) / 2 })
                .dropShadow()
        }
    }

    /** The inventory with a place for every button around it. */
    @Composable
    private fun Board() {
        val left = PAD + EDGE
        val top = EDGE + 4
        Box {
            Box {
                val slot = selected
                if (slot == null) Grid() else key(slot.id, loaded) { SlotEditor(slot) }
            }.size(MENU_WIDTH, MENU_HEIGHT).at(left, top).outlined(width = 1f) { GuiTheme.surface.rgba }
            for (slot in InventoryButtons.slots) key(slot.id) {
                Place(slot, InventoryButtons.xOf(slot, left, MENU_WIDTH), InventoryButtons.yOf(slot, top, MENU_HEIGHT))
            }
        }.size(WIDTH, BOARD).background(0f) { GuiTheme.background.rgba }
    }

    @Composable
    private fun Place(slot: InventoryButtons.Slot, placeX: Int, placeY: Int) {
        val tip = watch { if (slot.command.isEmpty()) "" else slot.label.ifEmpty { "/${slot.command}" } + if (slot.enabled) "" else " §7(off)" }
        Box().size(InventoryButtons.SIZE).at(placeX, placeY)
            .tooltip(tip, 300)
            .clickable(onRightClick = { toggle(slot) }) { select(slot) }
            .drawBehind { graphics ->
                val outline = when {
                    slot === selected || Pointer.isOver(x, y, width, height) -> Colors.WHITE
                    slot.isShown -> idle
                    else -> off
                }
                if (slot.command.isNotEmpty() || slot.icon.isNotEmpty()) {
                    InventoryButtons.drawButton(graphics, slot, x, y, outline)
                    if (!slot.isShown) graphics.nextStratum()
                    if (!slot.isShown) graphics.fill(x + 1, y + 1, right - 1, bottom - 1, shade.rgba)
                } else {
                    graphics.fill(x, y, right, bottom, outline.rgba)
                    graphics.fill(x + 1, y + 1, right - 1, bottom - 1, GuiTheme.background.rgba)
                    graphics.textCentered("+", x, y, right, bottom, idle.rgba)
                }
            }
    }

    /** What the middle shows until a button is clicked: an outline of the inventory's slots. */
    @Composable
    private fun Grid() {
        Box().size(MENU_WIDTH, MENU_HEIGHT).drawBehind { graphics ->
            graphics.textCentered("§lYour inventory", x, y + 22, right, y + 34)
            graphics.textCentered("Click a button around it", x, y + 38, right, y + 50, GuiTheme.disabledText.rgba)
            for (row in 0..3) for (column in 0..8) {
                val cellX = x + 7 + column * CELL
                val cellY = y + 83 + row * CELL + if (row == 3) 4 else 0
                graphics.fill(cellX + 1, cellY + 1, cellX + CELL - 1, cellY + CELL - 1, GuiTheme.background.rgba)
            }
        }
    }

    @Composable
    private fun SlotEditor(slot: InventoryButtons.Slot) {
        val inner = MENU_WIDTH - PAD * 2
        val on = watch { slot.enabled }
        Box {
            Switch(on) { toggle(slot) }.at(MENU_WIDTH - PAD - 24, 7)

            TextBox(commandText, { editCommand(slot, it) }, placeholder = "/wardrobe", maxLength = InventoryButtons.MAX_COMMAND)
                .size(inner, FIELD).at(PAD, 34)

            TextBox(
                iconText, { editIcon(slot, it) }, placeholder = "Item ID, Tab to complete", maxLength = 64,
                onTab = iconCompleter::next, suggestion = remember(iconText) { iconCompleter.rest(iconText) },
            ).size(inner - 22, FIELD).at(PAD, 64)
            Box().size(FIELD).at(MENU_WIDTH - PAD - 17, 64).drawBehind { graphics ->
                val stack = slot.stack
                if (!stack.isEmpty) graphics.item(stack, x, y)
            }

            TextBox(labelText, { editLabel(slot, it) }, placeholder = "Shows the command if empty", maxLength = 48)
                .size(inner, FIELD).at(PAD, 94)

            val third = (inner - 8) / 3
            Button("Default", third, FIELD) {
                slot.set(InventoryButtons.defaultFor(slot))
                reload("§aBack to its default.")
            }.at(PAD, 142)
            Button("Clear", third, FIELD) {
                slot.set(null)
                reload("§aCleared.")
            }.at(PAD + third + 4, 142)
            Button("Done", third, FIELD) { select(null) }.at(PAD + (third + 4) * 2, 142)
        }.size(MENU_WIDTH, MENU_HEIGHT).drawBehind { graphics ->
            val textX = x + PAD
            graphics.textMiddle("§l${slot.title}", textX, y + 6, y + 18)
            graphics.textMiddle("Command", textX, y + 22, y + 34, GuiTheme.disabledText.rgba)
            graphics.textMiddle("Icon §8(vanilla or SkyBlock ID)", textX, y + 52, y + 64, GuiTheme.disabledText.rgba)
            graphics.textMiddle("Tooltip §8(optional)", textX, y + 82, y + 94, GuiTheme.disabledText.rgba)
            val note = when {
                slot.command.isEmpty() -> "§7Enter a command to show it."
                iconText.isNotBlank() && InventoryButtons.iconFor(iconText) == null -> "§cNo item called \"${iconText.trim()}\"."
                !slot.enabled -> "§7Off: not shown in game."
                else -> "§aShown in game."
            }
            graphics.textMiddle(ellipsized(note, inner), textX, y + 118, y + 132)
        }
    }

    @Composable
    private fun Presets() {
        val names = InventoryButtons.PRESETS.keys.toList()
        val buttonWidth = (INNER - (names.size - 1) * 4) / names.size
        Box {
            MenuParts.Label("Presets", INNER, "§8replace every button").at(PAD, 0)
            names.forEachIndexed { index, name ->
                key(name) {
                    Button(if (armedPreset == name) "Sure?" else name, buttonWidth, FIELD) { clickPreset(name) }
                        .at(PAD + index * (buttonWidth + 4), MenuParts.LABEL + 3)
                }
            }
        }.size(WIDTH, MenuParts.LABEL + PRESET_ROW).background(0f) { GuiTheme.background.rgba }
    }

    // --- editing

    private fun select(slot: InventoryButtons.Slot?) {
        InventoryButtons.save()
        selected = slot
        reload("")
    }

    private fun toggle(slot: InventoryButtons.Slot) {
        armedPreset = null
        slot.enabled = !slot.enabled
        InventoryButtons.save()
        status = if (slot.enabled && slot.command.isEmpty()) "§7${slot.title} needs a command first." else ""
    }

    /** Typing the first command of an empty place also turns it on. */
    private fun editCommand(slot: InventoryButtons.Slot, text: String) {
        commandText = text
        val command = InventoryButtons.cleanCommand(text)
        if (slot.command.isEmpty() && command.isNotEmpty()) slot.enabled = true
        slot.command = command
    }

    /** Unknown ids are not stored, so the button keeps its last icon while you type. */
    private fun editIcon(slot: InventoryButtons.Slot, text: String) {
        iconText = text
        val id = text.trim()
        if (id.isEmpty() || InventoryButtons.iconFor(id) != null) slot.icon = id
    }

    private fun editLabel(slot: InventoryButtons.Slot, text: String) {
        labelText = text
        slot.label = text.trim()
    }

    private fun clickPreset(name: String) {
        if (armedPreset != name) {
            armedPreset = name
            status = "§7Click again to replace every button with §f$name§7."
            return
        }
        InventoryButtons.applyPreset(name)
        selected = null
        reload("§aApplied the $name preset.")
    }

    /** Fills the text boxes from the selected slot. */
    private fun reload(message: String) {
        val slot = selected
        commandText = slot?.command?.ifEmpty { null }?.let { "/$it" }.orEmpty()
        iconText = slot?.icon.orEmpty()
        labelText = slot?.label.orEmpty()
        armedPreset = null
        status = message
        loaded++
        InventoryButtons.save()
    }

    // --- screen

    override fun init() {
        super.init()
        // The menu is taller than others, so it is drawn smaller where it would not fit.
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
        armedPreset = null
        status = ""
        super.removed()
    }
}
