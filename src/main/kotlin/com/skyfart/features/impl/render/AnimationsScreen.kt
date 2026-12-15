package com.skyfart.features.impl.render

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.textCentered
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.features.Module
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Row
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.roundedRect
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

/**
 * The Animations & Size menu (`/sf animations`, `/animations`): two tabs, Item Animations and Player Size, each
 * with the module's switch and its settings in two columns, drawn like the ClickGUI (charcoal panel, white text and
 * accents). The Item Animations tab also holds presets and clipboard import/export.
 */
object AnimationsScreen : SkyFartScreen(Component.literal("Animations & Size")) {

    enum class Tab(val title: String) { ITEM_ANIMATIONS("Item Animations"), PLAYER_SIZE("Player Size") }

    private const val PAD = 8
    private const val COLUMN = GuiTheme.ROW_WIDTH
    private const val WIDTH = COLUMN * 2 + PAD * 3
    private const val HEADER = 22
    private const val TABS = 22
    private const val MODULE_ROW = 24
    private const val FOOTER = 8
    private const val LABEL = 16
    private const val PRESET = 16

    private var tab by mutableStateOf(Tab.ITEM_ANIMATIONS)
    private var presetName by mutableStateOf("")

    fun open(tab: Tab = Tab.ITEM_ANIMATIONS) {
        this.tab = tab
        SkyFart.openScreen(this)
    }

    private fun panelHeight() = (ui.height - 40).coerceIn(160, 400)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                Box().size(WIDTH, HEADER).drawBehind { graphics ->
                    graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.top(GuiTheme.RADIUS))
                    graphics.textCentered("§lAnimations & Size", x, y, right, bottom)
                }
                Row {
                    for (entry in Tab.entries) key(entry) { TabButton(entry) }
                }.background(0f) { GuiTheme.background.rgba }

                val current = watch { tab }
                PartRow(current)

                ScrollColumn(WIDTH, { panelHeight() - HEADER - TABS - MODULE_ROW - FOOTER }) {
                    Row(PAD) {
                        if (current == Tab.ITEM_ANIMATIONS) {
                            Column {
                                Label("Position")
                                Settings(ItemAnimations, ItemAnimations.POSITION_SETTINGS.subList(0, 3))
                                Label("Rotation")
                                Settings(ItemAnimations, ItemAnimations.POSITION_SETTINGS.subList(3, 6))
                                Label("Scale")
                                Settings(ItemAnimations, ItemAnimations.POSITION_SETTINGS.subList(6, 9))
                            }
                            Column {
                                Label("Swing & Classic")
                                Settings(ItemAnimations, ItemAnimations.OPTION_SETTINGS)
                                Settings(ItemAnimations, listOf("Menu Key"))
                                Presets()
                            }
                        } else {
                            Column {
                                Label("Size")
                                Settings(ItemAnimations, PlayerSize.MENU_SETTINGS.subList(1, 6))
                            }
                            Column {
                                Label("Who")
                                Settings(ItemAnimations, PlayerSize.MENU_SETTINGS.subList(6, 8))
                                Label("Shortcut")
                                Settings(ItemAnimations, listOf("Menu Key"))
                            }
                        }
                    }.offset({ PAD })
                }.background(0f) { GuiTheme.background.rgba }

                Box().size(WIDTH, FOOTER).drawBehind { graphics ->
                    graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.bottom(GuiTheme.RADIUS))
                }
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - panelHeight()) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun TabButton(entry: Tab) {
        val hover = rememberHover()
        val selected = watch { tab == entry }
        Box()
            .size(WIDTH / 2, TABS)
            .hoverable(hover)
            .clickable { tab = entry }
            .drawBehind { graphics ->
                if (hover.value > 0f && !selected) graphics.fill(x, y, right, bottom, blend(GuiTheme.background.rgba, GuiTheme.enabledRow.rgba, hover.value))
                graphics.fill(x + PAD, bottom - 1, right - PAD, bottom, GuiTheme.surface.rgba)
                if (selected) graphics.fill(x + PAD, bottom - 2, right - PAD, bottom, GuiTheme.accent.rgba)
                graphics.textCentered(if (selected) "§l${entry.title}" else entry.title, x, y, right, bottom,
                    if (selected) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
            }
    }

    private fun partOn(part: Tab) = if (part == Tab.ITEM_ANIMATIONS) ItemAnimations.itemAnimations else PlayerSize.partOn

    private fun setPart(part: Tab, value: Boolean) {
        if (part == Tab.ITEM_ANIMATIONS) ItemAnimations.itemAnimations = value else PlayerSize.partOn = value
    }

    /** The tab's own switch; turning a part on also turns the Animations & Size module on. */
    @Composable
    private fun PartRow(part: Tab) {
        val on = watch { ItemAnimations.enabled && partOn(part) }
        Box {
            Switch(on) {
                if (on) setPart(part, false)
                else {
                    setPart(part, true)
                    if (!ItemAnimations.enabled) ItemAnimations.toggle()
                }
            }.at(WIDTH - PAD - 24, (MODULE_ROW - SWITCH_HEIGHT) / 2)
        }
            .size(WIDTH, MODULE_ROW)
            .background(0f) { GuiTheme.background.rgba }
            .drawBehind { graphics ->
                if (on) graphics.fill(x + 2, y + 5, x + 2 + GuiTheme.ACCENT_BAR, bottom - 5, GuiTheme.accent.rgba)
                graphics.textMiddle(part.title, x + PAD + 4, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
                val note = when {
                    on -> "§7on"
                    !ItemAnimations.enabled -> "§8module off: settings are kept"
                    else -> "§8off: settings are kept"
                }
                graphics.textMiddle(note, right - PAD - 30 - mc.font.width(note), y, bottom, GuiTheme.disabledText.rgba)
            }
    }

    @Composable
    private fun Label(title: String) {
        Box().size(COLUMN, LABEL).drawBehind { graphics ->
            graphics.fill(x, bottom - 1, right, bottom, GuiTheme.surface.rgba)
            graphics.textMiddle("§l$title", x + 2, y, bottom - 1, Colors.WHITE.rgba)
        }
    }

    /** The module's own setting widgets (sliders with double-click input, switches, selectors). */
    @Composable
    private fun Settings(module: Module, names: List<String>) {
        for (name in names) {
            val setting = module.settings[name] as? RenderableSetting<*> ?: continue
            key(name) {
                val visible = watch { setting.visibilityDependency?.invoke() != false }
                if (visible) setting.Content()
            }
        }
    }

    @Composable
    private fun Presets() {
        Label("Presets")
        val names = watch { (ItemAnimations.visibleBuiltIns.keys + ItemAnimations.saved.keys).toList() }
        val deleted = watch { ItemAnimations.hiddenBuiltIns.size }
        for (name in names) key(name) {
            Box {
                Button(name, COLUMN - PRESET - 4, PRESET - 2) { apply(name) }.at(0, 1)
                Button("×", PRESET - 2, PRESET - 2) {
                    ItemAnimations.delete(name)
                    modMessage("§7Deleted preset §f$name§7.")
                }.at(COLUMN - PRESET + 2, 1)
            }.size(COLUMN, PRESET)
        }
        if (deleted > 0) Box {
            Button("Restore Defaults ($deleted)", COLUMN, PRESET - 2) {
                ItemAnimations.restoreDefaults()
                modMessage("§fRestored the built-in presets.")
            }.at(0, 1)
        }.size(COLUMN, PRESET)
        Box {
            TextBox(presetName, { presetName = it }, placeholder = "Preset name...", maxLength = 24)
                .size(COLUMN - 46, 16).at(0, 3)
            Button("Save", 42, 16) { save() }.at(COLUMN - 42, 3)
        }.size(COLUMN, 22)
        Label("Share")
        Box {
            Button("Export", 50, 16) { ItemAnimations.export() }.at(0, 3)
            Button("Import", 50, 16) { ItemAnimations.import() }.at(55, 3)
            Button("Reset", 50, 16) {
                ItemAnimations.applyValues(ItemAnimations.Values())
                modMessage("§fReset the animation settings to vanilla.")
            }.at(110, 3)
        }.size(COLUMN, 22)
    }

    private fun apply(name: String) {
        val values = ItemAnimations.preset(name) ?: return
        ItemAnimations.applyValues(values)
        ItemAnimations.turnOn()
        modMessage("§fApplied the §7$name§f preset.")
    }

    private fun save() {
        val name = presetName.trim()
        if (name.isEmpty()) return modMessage("§7Type a name for the preset first.")
        if (name.lowercase() in ItemAnimations.visibleBuiltIns) return modMessage("§7\"$name\" is a built-in preset; pick another name.")
        ItemAnimations.save(name)
        presetName = ""
        modMessage("§fSaved the current settings as §7$name§f.")
    }

    override fun init() {
        super.init()
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    override fun onClose() {
        super.onClose()
        com.skyfart.features.ModuleManager.saveAll()
    }
}
