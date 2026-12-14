package com.skyfart.features.impl.chat

import androidx.compose.runtime.*
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.FocusRequester
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.onKey
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.roundedRect
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

/**
 * The Chat Bloat menu (`/sf bloat`): a search bar, every preset under its group with a switch, the Custom Filters
 * section (switch and delete button per filter) and a box to add a filter. Drawn like the ClickGUI: charcoal panel,
 * white text and accents, at the ClickGUI's size.
 */
object ChatBloatScreen : SkyFartScreen(Component.literal("Chat Bloat")) {

    private const val WIDTH = 280
    private const val HEADER = 22
    private const val SEARCH = 26
    private const val FOOTER = 26
    private const val ROW = 20
    private const val GROUP = 18
    private const val PAD = 8
    private const val SWITCH_WIDTH = 24
    private const val DELETE = 14

    private var search by mutableStateOf("")
    private var draft by mutableStateOf("")
    private val searchFocus = FocusRequester()

    private fun panelHeight() = (ui.height - 40).coerceIn(140, 360)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                Box().size(WIDTH, HEADER).drawBehind { graphics ->
                    graphics.roundedTop(x, y, right, bottom)
                    graphics.textCentered("§lChat Bloat", x, y, right, bottom)
                    val state = if (ChatBloat.enabled) "§7${ChatBloat.hiddenCount} hidden" else "§8module off"
                    graphics.textMiddle(state, right - PAD - mc.font.width(state), y, bottom, GuiTheme.disabledText.rgba)
                }
                Box {
                    TextBox(search, { search = it }, placeholder = "Search...", maxLength = 32, focusRequester = searchFocus)
                        .size(WIDTH - PAD * 2, 18).at(PAD, 2)
                }.size(WIDTH, SEARCH).background(0f) { GuiTheme.background.rgba }

                ScrollColumn(WIDTH, { panelHeight() - HEADER - SEARCH - FOOTER }) {
                    for (group in ChatBloat.groups) key(group) { PresetGroup(group) }
                    CustomGroup()
                }.background(0f) { GuiTheme.background.rgba }

                Box {
                    TextBox(draft, { draft = it }, placeholder = "Text to hide...", maxLength = 120)
                        .size(WIDTH - PAD * 2 - 48, 18).at(PAD, 3)
                    Button("Add", 42, 18) { addDraft() }.at(WIDTH - PAD - 42, 3)
                }
                    .size(WIDTH, FOOTER)
                    .onKey { event -> isEnter(event.key).also { if (it) addDraft() } }
                    .drawBehind { graphics -> graphics.roundedBottom(x, y, right, bottom) }
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - panelHeight()) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun PresetGroup(group: String) {
        val query = search.trim()
        val presets = ChatBloat.presets.filter { it.group == group }
        val visible = if (query.isEmpty() || group.contains(query, true)) presets
        else presets.filter { it.name.contains(query, true) || it.description.contains(query, true) }
        if (visible.isEmpty()) return
        GroupHeader(group)
        for (preset in visible) key(preset.id) {
            val on = watch { ChatBloat.isEnabled(preset) }
            ToggleRow(preset.name, preset.description, on) { ChatBloat.setEnabled(preset, !on) }
        }
    }

    @Composable
    private fun CustomGroup() {
        val query = search.trim()
        val filters = watch { ChatBloat.customFilters.map { it.text to it.enabled } }
        val visible = if (query.isEmpty() || ChatBloat.CUSTOM.contains(query, true)) filters
        else filters.filter { it.first.contains(query, true) }
        if (query.isNotEmpty() && visible.isEmpty() && !ChatBloat.CUSTOM.contains(query, true)) return
        GroupHeader("${ChatBloat.CUSTOM} (${filters.size})")
        if (filters.isEmpty()) {
            Box().size(WIDTH, ROW).drawBehind { graphics ->
                graphics.textMiddle("Add text below, or /sf filter \"text\"", x + PAD + 4, y, bottom, GuiTheme.disabledText.rgba)
            }
        }
        for ((text, on) in visible) key(text) {
            ToggleRow(text, "Hides every message containing this text.", on, onDelete = {
                ChatBloat.customFilters.firstOrNull { it.text == text }?.let(ChatBloat::remove)
            }) {
                ChatBloat.customFilters.firstOrNull { it.text == text }?.let { ChatBloat.setEnabled(it, !on) }
            }
        }
    }

    @Composable
    private fun GroupHeader(title: String) {
        Box().size(WIDTH, GROUP).drawBehind { graphics ->
            graphics.fill(x + PAD, bottom - 1, right - PAD, bottom, GuiTheme.surface.rgba)
            graphics.textMiddle("§l$title", x + PAD, y, bottom, Colors.WHITE.rgba)
        }
    }

    @Composable
    private fun ToggleRow(label: String, description: String, on: Boolean, onDelete: (() -> Unit)? = null, onToggle: () -> Unit) {
        val hover = rememberHover()
        val switchX = WIDTH - PAD - SWITCH_WIDTH - (if (onDelete != null) DELETE + 6 else 0)
        val textWidth = switchX - PAD - 4 - 6
        Box {
            Switch(on, onToggle).at(switchX, (ROW - SWITCH_HEIGHT) / 2)
            if (onDelete != null) Button("×", DELETE, DELETE, onClick = onDelete).at(WIDTH - PAD - DELETE, (ROW - DELETE) / 2)
        }
            .size(WIDTH, ROW)
            .hoverable(hover)
            .tooltip(description)
            .drawBehind { graphics ->
                if (hover.value > 0f) graphics.fill(x, y, right, bottom, blend(GuiTheme.background.rgba, GuiTheme.enabledRow.rgba, hover.value))
                if (on) graphics.fill(x + 2, y + 4, x + 2 + GuiTheme.ACCENT_BAR, bottom - 4, GuiTheme.accent.rgba)
                val shown = if (mc.font.width(label) <= textWidth) label else mc.font.plainSubstrByWidth(label, textWidth - mc.font.width("…")) + "…"
                graphics.textMiddle(shown, x + PAD + 4, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
            }
    }

    private fun addDraft() {
        val text = draft.trim()
        if (text.isEmpty()) return
        ChatBloat.announce(ChatBloat.addOrToggle(text))
        draft = ""
    }

    private fun isEnter(key: Int) = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER

    private fun GuiGraphicsExtractor.roundedTop(x0: Int, y0: Int, x1: Int, y1: Int) =
        roundedRect(x0, y0, x1, y1, GuiTheme.background.rgba, Corners.top(GuiTheme.RADIUS))

    private fun GuiGraphicsExtractor.roundedBottom(x0: Int, y0: Int, x1: Int, y1: Int) =
        roundedRect(x0, y0, x1, y1, GuiTheme.background.rgba, Corners.bottom(GuiTheme.RADIUS))

    override fun init() {
        super.init()
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
        ui.focus(searchFocus)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }
}
