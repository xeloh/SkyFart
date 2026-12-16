package com.skyfart.features.impl.inventory

import androidx.compose.runtime.*
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.outlined
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.customize.Completer
import com.skyfart.features.impl.customize.CustomItems
import com.skyfart.features.impl.customize.SkyBlockItems
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Pointer
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.tag
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.roundedRectOutlined
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack

/**
 * What floats over the inventory in the Inventory Buttons edit mode ([InventoryButtonsScreen]): the editor of the
 * selected place, and the controls in the top right corner. Written for SkyFart.
 */
object InventoryButtonsPanel {

    private const val PAD = MenuParts.PAD
    const val WIDTH = 176
    private const val INNER = WIDTH - PAD * 2
    private const val FIELD = 16
    private const val PICK = 22
    private const val PICKS_HEIGHT = PICK * 4
    private const val PICKS_TOP = 172
    const val HEIGHT = PICKS_TOP + PICKS_HEIGHT + PAD

    private const val BAR_PAD = 5
    private const val BAR_BUTTON = 52
    const val BAR_WIDTH = BAR_BUTTON * 3 + BAR_PAD * 4
    private const val BAR_CLOSED = FIELD + BAR_PAD * 2 + 22
    private const val BAR_OPEN = BAR_CLOSED + FIELD * 2 + BAR_PAD * 2
    val barHeight: Int get() = if (layoutsOpen) BAR_OPEN else BAR_CLOSED

    /** Marks what takes the mouse instead of the inventory behind it. */
    private val PANEL = Any()

    /** Where the editor goes, in [ui]'s own pixels. */
    var x = 0
    var y = 0

    var selected by mutableStateOf<InventoryButtons.Slot?>(null)
        private set

    private var commandText by mutableStateOf("")
    private var iconText by mutableStateOf("")
    private var labelText by mutableStateOf("")
    private var search by mutableStateOf("")

    /** Bumped when the text boxes have to be filled again from the slot. */
    private var loaded by mutableIntStateOf(0)

    private var layoutsOpen by mutableStateOf(false)

    /** The layout clicked once; a second click replaces every button with it. */
    private var armedLayout by mutableStateOf<String?>(null)

    private val itemIds: List<String> by lazy { BuiltInRegistries.ITEM.keySet().map { it.toString() }.filter { it != "minecraft:air" }.sorted() }
    private val iconCompleter = Completer { typed -> if (':' in typed) itemIds else SkyBlockItems.ids + itemIds }
    private val commands = InventoryButtons.PICKS.map { it.command }.sorted()
    private val commandCompleter = Completer { typed -> if (typed.startsWith("/")) commands.map { "/$it" } else commands }

    private val pickIcons: Map<InventoryButtons.Preset, ItemStack> by lazy {
        InventoryButtons.PICKS.associateWith { pick -> CustomItems.itemFor(pick.icon)?.let(::ItemStack) ?: ItemStack.EMPTY }
    }

    private val pickOutline = Color(46, 46, 46)

    val ui: UiHost by lazy {
        UiHost {
            Box {
                val slot = selected
                if (slot != null) key(slot.id, loaded) { Editor(slot) }
                Controls()
            }
        }
    }

    /** Whether the panels are at [mouseX], [mouseY] (in the screen's pixels), so the inventory is not. */
    fun isOver(mouseX: Double, mouseY: Double): Boolean = ui.hitTest(mouseX, mouseY) === PANEL

    // --- the selected place

    @Composable
    private fun Editor(slot: InventoryButtons.Slot) {
        val on = watch { slot.config.enabled }
        val borderless = watch { slot.config.borderless }
        Box {
            Switch(on) { slot.toggle() }.at(WIDTH - PAD - 24, 4).tooltip("Shows or hides this button in game.")

            TextBox(
                commandText, { editCommand(slot, it) }, placeholder = "/wardrobe", maxLength = InventoryButtons.MAX_COMMAND,
                onTab = commandCompleter::next, suggestion = remember(commandText) { commandCompleter.rest(commandText) },
            ).size(INNER, FIELD).at(PAD, 34)

            TextBox(
                iconText, { editIcon(slot, it) }, placeholder = "Item ID or head texture", maxLength = InventoryButtons.MAX_ICON,
                onTab = iconCompleter::next, suggestion = remember(iconText) { iconCompleter.rest(iconText) },
            ).size(INNER - 24, FIELD).at(PAD, 64)
            // The button as it looks in game.
            Box().size(InventoryButtons.SIZE, InventoryButtons.SIZE).at(WIDTH - PAD - InventoryButtons.SIZE, 63)
                .drawBehind { graphics -> InventoryButtons.drawButton(graphics, slot, x, y, InventoryButtons.border, false) }

            TextBox(labelText, { editLabel(slot, it) }, placeholder = "Shows the command if empty", maxLength = 48)
                .size(INNER, FIELD).at(PAD, 94)

            Button(if (borderless) "Transparent" else "Dark Slot", INNER - 64, FIELD) {
                slot.config = slot.config.copy(borderless = !slot.config.borderless)
                InventoryButtons.save()
            }.at(PAD, 114).tooltip("Background\nDark Slot: the icon on a dark slot.\nTransparent: only the icon.")
            Button("Use for All", 60, FIELD) {
                for (other in InventoryButtons.slots) other.config = other.config.copy(borderless = slot.config.borderless)
                InventoryButtons.save()
            }.at(WIDTH - PAD - 60, 114).tooltip("Gives every button this background.")

            val third = (INNER - 8) / 3
            Button("Default", third, FIELD) {
                slot.set(InventoryButtons.defaultFor(slot))
                reload()
            }.at(PAD, 133)
            Button("Clear", third, FIELD) {
                slot.set(null)
                reload()
            }.at(PAD + third + 4, 133)
            Button("Close", third, FIELD) { select(null) }.at(PAD + (third + 4) * 2, 133)

            Picks()
        }
            .size(WIDTH, HEIGHT)
            .offset({ this@InventoryButtonsPanel.x }, { this@InventoryButtonsPanel.y })
            .tag(PANEL)
            .dropShadow()
            .outlined { GuiTheme.background.rgba }
            .drawBehind { graphics ->
                fun label(text: String, top: Int) = graphics.textMiddle(text, x + PAD, y + top, y + top + 10, GuiTheme.disabledText.rgba)
                graphics.textMiddle("§l${slot.title}", x + PAD, y + 4, y + 20)
                label("Command §8(Tab completes)", 23)
                val unknown = iconText.isNotBlank() && iconText.trim() != slot.config.icon
                label(if (unknown) "Icon §cnot found" else "Icon §8(vanilla or SkyBlock ID)", 53)
                label("Tooltip §8(optional)", 83)
            }
    }

    @Composable
    private fun Picks() {
        val query = search.trim().removePrefix("/").lowercase()
        val matches = InventoryButtons.PICKS.filter { query in it.label.lowercase() || query in it.command }
        TextBox(search, { search = it }, placeholder = "Search quick picks", maxLength = 24).size(INNER, FIELD).at(PAD, 153)
        ScrollColumn(INNER, { PICKS_HEIGHT }) {
            for (pick in matches) key(pick.command) { Pick(pick) }
        }.at(PAD, PICKS_TOP)
    }

    @Composable
    private fun Pick(pick: InventoryButtons.Preset) {
        Box().size(INNER, PICK).clickable { use(pick) }.drawBehind { graphics -> drawPick(graphics, pick, x, y, right, bottom) }
    }

    private fun drawPick(graphics: GuiGraphicsExtractor, pick: InventoryButtons.Preset, x: Int, y: Int, right: Int, bottom: Int) {
        val used = selected?.config?.command == pick.command
        val fill = if (Pointer.isOver(x, y, right - x, bottom - y)) GuiTheme.surface else if (used) GuiTheme.enabledRow else GuiTheme.background
        graphics.roundedRectOutlined(x, y + 1, right, bottom - 1, fill.rgba, (if (used) Colors.WHITE else pickOutline).rgba, 1f, 4f)
        graphics.item(pickIcons.getValue(pick), x + 3, y + 3)
        graphics.textMiddle(ellipsized(pick.label, INNER - 28), x + 24, y + 2, y + 12)
        graphics.textMiddle(ellipsized("§8/${pick.command}", INNER - 28), x + 24, y + 11, y + 21, GuiTheme.disabledText.rgba)
    }

    // --- the controls in the corner

    @Composable
    private fun Controls() {
        val on = watch { InventoryButtons.enabled }
        Box {
            Button(if (on) "Buttons: On" else "§cButtons: Off", BAR_BUTTON, FIELD) { InventoryButtons.toggle() }.at(BAR_PAD, BAR_PAD)
                .tooltip("Turns all Inventory Buttons on or off.")
            Button("Layouts", BAR_BUTTON, FIELD) {
                layoutsOpen = !layoutsOpen
                armedLayout = null
            }.at(BAR_PAD * 2 + BAR_BUTTON, BAR_PAD)
            Button("Done", BAR_BUTTON, FIELD) { InventoryButtonsScreen.exit() }.at(BAR_PAD * 3 + BAR_BUTTON * 2, BAR_PAD)

            if (layoutsOpen) {
                val buttonWidth = (BAR_WIDTH - BAR_PAD * 3) / 2
                InventoryButtons.PRESETS.keys.forEachIndexed { index, name ->
                    key(name) {
                        Button(if (armedLayout == name) "§cReplace all?" else name, buttonWidth, FIELD) { clickLayout(name) }
                            .at(BAR_PAD + index % 2 * (buttonWidth + BAR_PAD), FIELD + BAR_PAD * 2 + index / 2 * (FIELD + BAR_PAD))
                    }
                }
            }
        }
            .size(BAR_WIDTH, if (layoutsOpen) BAR_OPEN else BAR_CLOSED)
            .offset({ ui.width - BAR_WIDTH - BAR_PAD }, { BAR_PAD })
            .tag(PANEL)
            .outlined { GuiTheme.background.rgba }
            .drawBehind { graphics ->
                graphics.textMiddle("Click: edit  ·  Drag: move or swap", x + BAR_PAD, bottom - 23, bottom - 13, GuiTheme.disabledText.rgba)
                graphics.textMiddle("Right-click: on or off  ·  Esc: done", x + BAR_PAD, bottom - 13, bottom - 3, GuiTheme.disabledText.rgba)
            }
    }

    private fun clickLayout(name: String) {
        if (armedLayout != name) {
            armedLayout = name
            return
        }
        InventoryButtons.applyPreset(name)
        layoutsOpen = false
        select(null)
    }

    // --- editing

    /** Opens the editor for [slot], or closes it. */
    fun select(slot: InventoryButtons.Slot?) {
        if (slot !== selected) search = ""
        selected = slot
        reload()
    }

    /** Puts a ready-made button on the selected place. */
    private fun use(pick: InventoryButtons.Preset) {
        selected?.set(pick)
        reload()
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

    fun InventoryButtons.Slot.toggle() {
        config = config.copy(enabled = !config.enabled)
        InventoryButtons.save()
    }

    /** Fills the text boxes from the selected place, and saves. */
    private fun reload() {
        val config = selected?.config ?: InventoryButtons.Config.EMPTY
        commandText = if (config.command.isEmpty()) "" else "/${config.command}"
        iconText = config.icon
        labelText = config.label
        armedLayout = null
        loaded++
        InventoryButtons.save()
    }

    /** Saves and closes everything. The config holds the module's own switch. */
    fun close() {
        ui.dismiss()
        select(null)
        layoutsOpen = false
        InventoryButtons.config?.save()
    }

    /** Scales the panels like SkyFart's other menus, or smaller where the editor would not fit on the screen. */
    fun fit(width: Int, height: Int) {
        val scale = ClickGUIModule.clickGuiScale / (mc.window.guiScale * InventoryScale.current())
        ui.scale = minOf(scale, width / (WIDTH + 12f), height / (HEIGHT + 12f))
    }
}
