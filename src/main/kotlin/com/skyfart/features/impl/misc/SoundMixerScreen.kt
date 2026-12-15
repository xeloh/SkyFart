package com.skyfart.features.impl.misc

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.settings.impl.Slider
import com.skyfart.clickgui.ui.MenuParts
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
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.FocusRequester
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.clickable
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.roundedRect
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent

/**
 * The Sound Mixer menu (`/sf sounds`): recently heard and changed sounds, and a search over every sound the game
 * knows. Each row has a volume slider and an on/off switch; clicking a sound's name plays it once.
 */
object SoundMixerScreen : SkyFartScreen(Component.literal("Sound Mixer")) {

    private const val WIDTH = 330
    private const val HEADER = 22
    private const val SEARCH = 26
    private const val FOOTER = 26
    private const val ROW = 20
    private const val GROUP = 18
    private const val PAD = 8
    private const val SLIDER = 80
    private const val SWITCH_WIDTH = 24
    private const val MAX_RESULTS = 80

    private var search by mutableStateOf("")
    private val searchFocus = FocusRequester()

    /** Every sound id, loaded once the menu opens (resource packs and servers can add sounds). */
    private var allSounds: List<String> = emptyList()

    /** Readable name of every sound id. */
    private var names: Map<String, String> = emptyMap()

    private class Lists(val recent: List<String>, val changed: List<String>)

    private var lists by mutableStateOf(Lists(emptyList(), emptyList()))

    private fun takeSnapshot() {
        lists = Lists(SoundMixer.recent.take(20), SoundMixer.entries.keys.sortedBy { SoundMixer.displayName(it) })
    }

    fun open() = SkyFart.openScreen(this)

    private fun panelHeight() = (ui.height - 40).coerceIn(140, 380)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                Box().size(WIDTH, HEADER).drawBehind { graphics ->
                    graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.top(GuiTheme.RADIUS))
                    graphics.textCentered("§lSound Mixer", x, y, right, bottom)
                    val state = if (SoundMixer.enabled) "§7${SoundMixer.entries.size} changed" else "§8module off"
                    graphics.textMiddle(state, right - PAD - mc.font.width(state), y, bottom, GuiTheme.disabledText.rgba)
                }
                MenuParts.ModuleSwitch(SoundMixer, WIDTH)
                Box { Column { MenuParts.Settings(SoundMixer, listOf("Mixer Key")) }.at(PAD, 0) }.size(WIDTH, GuiTheme.ROW_HEIGHT).background(0f) { GuiTheme.background.rgba }
                Box {
                    TextBox(search, { search = it }, placeholder = "Search ${allSounds.size} sounds...", maxLength = 48, focusRequester = searchFocus)
                        .size(WIDTH - PAD * 2, 18).at(PAD, 2)
                }.size(WIDTH, SEARCH).background(0f) { GuiTheme.background.rgba }

                ScrollColumn(WIDTH, { panelHeight() - HEADER - MenuParts.MODULE_ROW - GuiTheme.ROW_HEIGHT - SEARCH - FOOTER }) {
                    // The lists are snapshots: sounds playing in the world or a slider being dragged never reorder
                    // rows. They change only when the menu opens, on Refresh, or when the search changes.
                    val query = search.trim().lowercase()
                    val snapshot = lists
                    if (query.isEmpty()) {
                        Group("Recently Played", snapshot.recent, "Sounds you hear show up here (press Refresh).")
                        Group("Changed (${snapshot.changed.size})", snapshot.changed, "Sounds you turn down or off show up here.")
                    } else {
                        val matches = remember(query, snapshot) {
                            allSounds.filter { query in it || query in names.getValue(it).lowercase() }
                        }
                        val title = if (matches.size > MAX_RESULTS) "Results (first $MAX_RESULTS of ${matches.size})" else "Results (${matches.size})"
                        Group(title, matches.take(MAX_RESULTS), "No sound matches \"$query\".")
                    }
                }.background(0f) { GuiTheme.background.rgba }

                Box {
                    Button("Refresh", 60, 18) { takeSnapshot() }.at(WIDTH - PAD - 70 - 6 - 60, 3)
                    Button("Reset All", 70, 18) {
                        SoundMixer.resetAll()
                        takeSnapshot()
                    }.at(WIDTH - PAD - 70, 3)
                }
                    .size(WIDTH, FOOTER)
                    .drawBehind { graphics ->
                        graphics.roundedRect(x, y, right, bottom, GuiTheme.background.rgba, Corners.bottom(GuiTheme.RADIUS))
                        graphics.textMiddle("§8Click a name to hear it.", x + PAD, y, bottom, GuiTheme.disabledText.rgba)
                    }
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - panelHeight()) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun Group(title: String, ids: List<String>, empty: String) {
        Box().size(WIDTH, GROUP).drawBehind { graphics ->
            graphics.fill(x + PAD, bottom - 1, right - PAD, bottom, GuiTheme.surface.rgba)
            graphics.textMiddle("§l$title", x + PAD, y, bottom, Colors.WHITE.rgba)
        }
        if (ids.isEmpty()) Box().size(WIDTH, ROW).drawBehind { graphics ->
            graphics.textMiddle(empty, x + PAD + 4, y, bottom, GuiTheme.disabledText.rgba)
        }
        for (id in ids) key(id) { SoundRow(id) }
    }

    @Composable
    private fun SoundRow(id: String) {
        val hover = rememberHover()
        val volume = watch { SoundMixer.entry(id).volume }
        val on = watch { !SoundMixer.entry(id).muted }
        val label = names[id] ?: SoundMixer.displayName(id)
        val rawId = id.removePrefix("minecraft:")
        val switchX = WIDTH - PAD - SWITCH_WIDTH
        val percentWidth = mc.font.width("100%")
        val sliderX = switchX - 8 - percentWidth - 6 - SLIDER
        val textWidth = sliderX - PAD - 4 - 8
        Box {
            Box().size(textWidth, ROW).at(PAD + 4, 0).clickable { preview(id) }
            Slider(volume / 100f) { SoundMixer.setVolume(id, Math.round(it * 20) * 5) }.size(SLIDER, 11).at(sliderX, (ROW - 11) / 2)
            Switch(on) { SoundMixer.setMuted(id, on) }.at(switchX, (ROW - SWITCH_HEIGHT) / 2)
        }
            .size(WIDTH, ROW)
            .hoverable(hover)
            .tooltip(id)
            .drawBehind { graphics ->
                if (hover.value > 0f) graphics.fill(x, y, right, bottom, blend(GuiTheme.background.rgba, GuiTheme.enabledRow.rgba, hover.value))
                val changed = !on || volume != 100
                if (changed) graphics.fill(x + 2, y + 4, x + 2 + GuiTheme.ACCENT_BAR, bottom - 4, GuiTheme.accent.rgba)
                val shown = if (mc.font.width(label) <= textWidth) label else mc.font.plainSubstrByWidth(label, textWidth - mc.font.width("…")) + "…"
                graphics.textMiddle(shown, x + PAD + 4, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
                // The raw id, dimmed, in whatever room the name leaves.
                val idSpace = textWidth - mc.font.width(shown) - 6
                if (idSpace > 24) {
                    val idText = if (mc.font.width(rawId) <= idSpace) rawId else mc.font.plainSubstrByWidth(rawId, idSpace - mc.font.width("…")) + "…"
                    graphics.textMiddle("§8$idText", x + PAD + 4 + mc.font.width(shown) + 6, y, bottom, GuiTheme.disabledText.rgba)
                }
                val percent = if (on) "$volume%" else "off"
                graphics.textMiddle(percent, x + switchX - 8 - mc.font.width(percent), y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
            }
    }

    private fun preview(id: String) {
        val location = Identifier.tryParse(id) ?: return
        mc.soundManager.play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(location), 1f))
    }

    override fun init() {
        super.init()
        allSounds = mc.soundManager.availableSounds.map { it.toString() }
        names = allSounds.associateWith { SoundMixer.displayName(it) }
        allSounds = allSounds.sortedBy { names.getValue(it) }
        takeSnapshot()
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
        ui.focus(searchFocus)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    override fun onClose() {
        SoundMixer.persist()
        super.onClose()
    }
}
