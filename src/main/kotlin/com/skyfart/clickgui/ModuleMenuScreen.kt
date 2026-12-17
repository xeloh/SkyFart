package com.skyfart.clickgui

import com.skyfart.utils.render.keepPose
import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.ui.AnimatedVisibility
import com.skyfart.clickgui.ui.animateProgress
import com.skyfart.clickgui.ui.components.*
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.matchesSearch
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.Easing
import com.skyfart.ui.compose.*
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.Corners
import com.skyfart.utils.render.roundedRectOutlined
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import kotlin.math.PI

/**
 * A menu for a whole category of modules (`/sf dungeon`, `/sf kuudra`): on the left the tabs and a switch for
 * everything, on the right a bar with the search and below it one card per module, under the titles of their sections.
 *
 * The search looks through every tab. A click on a card shows or hides its settings, its switch turns the module on
 * (and shows the settings) or off.
 */
abstract class ModuleMenuScreen(private val heading: String, val tabs: List<Tab>) : SkyFartScreen(Component.literal(heading)) {

    class Section(val title: String, vararg modules: Module) {
        val modules: List<Module> = modules.toList()
    }

    class Tab(val title: String, vararg val sections: Section) {
        val modules: List<Module> = sections.flatMap { it.modules }
    }

    val modules: List<Module> = tabs.flatMap { it.modules }

    var tab by mutableStateOf(tabs.first())
    var search by mutableStateOf("")
    private var searching by mutableStateOf(false)

    /** The cards that show their settings. */
    private val expanded = mutableStateMapOf<Module, Boolean>()

    fun open() {
        endSearch()
        SkyFart.openScreen(this)
    }

    private val category get() = modules.first().category

    /** The Master Switch: off, no module of this menu runs, but each one's own switch stays as it is. */
    var master: Boolean
        get() = !category.paused
        set(value) = ModuleManager.pause(category, !value)

    private fun endSearch() {
        search = ""
        searching = false
    }

    private fun flip(module: Module) {
        module.toggle()
        expanded[module] = module.switchedOn
    }

    /** What a click on this point of the screen does to a card, for the self-test. */
    internal fun targetAt(x: Double, y: Double): Target? = hitAt(x, y) as? Target

    internal fun hitAt(x: Double, y: Double): Any? = ui.hitTest(x, y)

    internal fun scaleTo(scale: Float) {
        ui.scale = scale
    }

    /** The header of a card, or its switch. */
    internal data class Target(val module: Module, val switch: Boolean)

    internal fun isExpanded(module: Module) = expanded[module] == true

    private fun windowHeight() = (ui.height - 40).coerceIn(MIN_HEIGHT, MAX_HEIGHT)

    override val ui: UiHost by lazy {
        UiHost {
            Row {
                Sidebar()
                Canvas { graphics -> graphics.fill(x, y, right, bottom, BORDER.rgba) }.width(1).height { windowHeight() }
                Content()
            }
                .height { windowHeight() }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - windowHeight()) / 2 })
                .dropShadow()
                .background { GuiTheme.background.rgba }
        }
    }

    // --- sidebar

    @Composable
    private fun Sidebar() {
        Box {
            Canvas { graphics ->
                graphics.keepPose {
                    graphics.pose().translate(x + PAD + 0f, y + (BAR - 8 * TITLE_SCALE) / 2f + 1)
                    graphics.pose().scale(TITLE_SCALE)
                    graphics.text(mc.font, "§l$heading", 0, 0, Colors.WHITE.rgba, false)
                }
            }.size(SIDEBAR, BAR)
            Column(2) {
                for (entry in tabs) key(entry) { TabRow(entry) }
            }.at(0, BAR + 4)
            Box {
                Canvas { graphics ->
                    graphics.fill(x, y, right, y + 1, BORDER.rgba)
                    graphics.textMiddle("Master Switch", x + 2, y + 6, bottom)
                }
                    .size(SIDEBAR - PAD * 2, 24)
                    .tooltip("Off: nothing in this menu runs. The modules keep their own switches and settings, so turning it on again brings back exactly the ones that were on.")
                Switch(watch { master }) { master = !master }.at(SIDEBAR - PAD * 2 - 26, 7)
                Button("Edit HUD", SIDEBAR - PAD * 2, 17) { mc.setScreenAndShow(HudManager) }.at(0, 30)
            }.offset({ PAD }, { windowHeight() - PAD - 47 })
        }
            .width(SIDEBAR)
            .height { windowHeight() }
            .background(Corners.left(GuiTheme.RADIUS)) { RAIL.rgba }
    }

    @Composable
    private fun TabRow(entry: Tab) {
        val hover = rememberHover()
        val selected = animateProgress { tab === entry && search.isBlank() }
        Box()
            .size(SIDEBAR, TAB)
            .hoverable(hover)
            .clickable {
                tab = entry
                endSearch()
            }
            .drawBehind { graphics ->
                val lit = maxOf(selected.value, hover.value * 0.5f)
                if (lit > 0f) graphics.fill(x, y, right, bottom, blend(RAIL.rgba, GuiTheme.enabledRow.rgba, lit))
                if (selected.value > 0f) graphics.fill(x, y, x + GuiTheme.ACCENT_BAR, bottom, blend(RAIL.rgba, GuiTheme.accent.rgba, selected.value))
                graphics.textMiddle(entry.title, x + PAD, y, bottom, blend(FAINT.rgba, Colors.WHITE.rgba, lit))
                val on = entry.modules.count { it.switchedOn }
                if (on > 0) graphics.textMiddle("$on", right - PAD - mc.font.width("$on"), y, bottom, FAINT.rgba)
            }
    }

    // --- the bar with the title and the search

    @Composable
    private fun TopBar(title: String, note: String) {
        val open = searching || search.isNotEmpty()
        val shown = animateProgress(open, 200, Easing.EASE_IN_OUT)
        val focus = remember { FocusRequester() }
        val host = LocalHost.current
        LaunchedEffect(searching) { if (searching) host.focus(focus) }
        Box {
            Canvas { graphics ->
                graphics.textMiddle("§l$title", x + PAD, y, bottom)
                graphics.textMiddle(note, x + PAD + mc.font.width("§l$title") + 8, y, bottom, FAINT.rgba)
                graphics.fill(x, bottom - 1, right, bottom, BORDER.rgba)
            }.size(CONTENT, BAR)
            Box { TextBox(search, { search = it }, placeholder = "Search all modules...", maxLength = 24, focusRequester = focus).size(SEARCH, 17) }
                .width { (SEARCH * shown.value).toInt() }
                .clip { shown.value < 1f }
                .inert { !open }
                .offset({ CONTENT - PAD - 12 - 8 - (SEARCH * shown.value).toInt() }, { (BAR - 17) / 2 })
            Icon(GLASS, 12) { if (open) endSearch() else searching = true }
                .tooltip(if (open) "Close the search" else "Search all modules")
                .at(CONTENT - PAD - 12, (BAR - 12) / 2)
        }
    }

    // --- cards

    @Composable
    private fun Content() {
        val query = search.trim()
        val groups = remember(tab, query) {
            if (query.isEmpty()) tab.sections.map { it.title to it.modules }
            else tabs.map { tab -> tab.title to tab.modules.filter { matchesSearch(it, query) } }.filter { it.second.isNotEmpty() }
        }
        val found = groups.sumOf { it.second.size }
        Column {
            TopBar(
                if (query.isEmpty()) tab.title else "Search",
                if (query.isEmpty()) watch { onCount(tab.modules) } else if (found == 0) "nothing found" else "$found found",
            )
            // A new list starts at its top.
            key(tab, query) {
                ScrollColumn(CONTENT, { windowHeight() - BAR - 1 }, scrollbar = true) {
                    CompositionLocalProvider(LocalRowWidth provides ROW) {
                        Column(GAP) {
                            for ((title, modules) in groups) key(title) {
                                Divider(title)
                                for (module in modules) key(module) { Card(module) }
                            }
                            Box().size(CARD, 4)
                        }.offset({ PAD })
                    }
                }
            }
        }
    }

    /** The title of a section in the middle of a line. */
    @Composable
    private fun Divider(title: String) {
        Canvas { graphics ->
            val half = mc.font.width(title) / 2 + 8
            val center = (x + right) / 2
            val line = y + height / 2
            graphics.fill(x, line, center - half, line + 1, RULE.rgba)
            graphics.fill(center + half, line, right, line + 1, RULE.rgba)
            graphics.textCentered(title, x, y, right, bottom, GuiTheme.disabledText.rgba)
        }.size(CARD, 20)
    }

    @Composable
    private fun Card(module: Module) {
        val settings = remember { module.shownSettings }
        val lines = remember { mc.font.split(Component.literal(module.description), CARD - INSET * 2 - CONTROLS) }
        val header = INSET + 9 + 4 + lines.size * LINE + INSET - 2
        val open = expanded[module] == true
        val on = watch { module.switchedOn }
        val lit = animateProgress(watch { module.enabled })
        val hover = rememberHover()
        Column {
            Box {
                Box().size(CARD, header)
                    .tag(Target(module, switch = false))
                    .hoverable(hover)
                    .clickable(onRightClick = { expanded[module] = !open }) { expanded[module] = !open }
                    .drawBehind { graphics ->
                        if (lit.value > 0f) graphics.fill(x + 1, y + INSET, x + 1 + GuiTheme.ACCENT_BAR, bottom - INSET, GuiTheme.accent.withFade(lit.value))
                        val color = blend(GuiTheme.disabledText.rgba, Colors.WHITE.rgba, maxOf(lit.value, hover.value))
                        graphics.text(mc.font, "§l${module.name}", x + INSET, y + INSET, color, false)
                        lines.forEachIndexed { index, line -> graphics.text(mc.font, line, x + INSET, y + INSET + 13 + index * LINE, FAINT.rgba, false) }
                    }
                val turn = animateProgress(open)
                Icon(CHEVRON, 11, hovered = { hover.hovered }, rotation = { turn.value * QUARTER_TURN }) { expanded[module] = !open }
                    .at(CARD - INSET - 24 - 20, (header - 11) / 2)
                Box { Switch(on) { flip(module) }.tag(Target(module, switch = true)) }
                    .at(CARD - INSET - 24, (header - SWITCH_HEIGHT) / 2)
            }
            AnimatedVisibility(open) {
                Column {
                    Canvas { graphics -> graphics.fill(x + INSET, y, right - INSET, y + 1, BORDER.rgba) }.size(CARD, 5)
                    Column {
                        for (setting in settings) key(setting.name) {
                            AnimatedVisibility(watch { setting.isVisible }) { setting.Content() }
                        }
                    }.offset({ (CARD - ROW) / 2 })
                    Gap(5)
                }.width(CARD)
            }
        }.width(CARD).drawBehind { graphics ->
            graphics.roundedRectOutlined(x, y, right, bottom, SURFACE.rgba, blend(BORDER.rgba, OUTLINE.rgba, maxOf(lit.value, hover.value)), 1f, GuiTheme.RADIUS)
        }
    }

    private val Module.shownSettings: List<RenderableSetting<*>>
        get() = settings.values.filterIsInstance<RenderableSetting<*>>().filterNot { it.hidden }

    private fun onCount(modules: List<Module>) = "${modules.count { it.switchedOn }}/${modules.size} on${if (master) "" else " §c(Master Switch is off)"}"

    private fun Color.withFade(progress: Float): Int = blend(SURFACE.rgba, rgba, progress)

    override fun init() {
        super.init()
        // As large as the ClickGUI, or smaller where the window is too small for that.
        ui.scale = minOf(ClickGUIModule.clickGuiScale / mc.window.guiScale, width / (WIDTH + 16f), height / (MIN_HEIGHT + 40f))
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }

    override fun removed() {
        super.removed()
        ModuleManager.saveAll()
    }

    internal companion object {
        private const val PAD = 12
        private const val GAP = 6

        /** Between the edge of a card and its text. */
        private const val INSET = 10

        /** Width of a setting inside a card. */
        const val ROW = 440
        private const val CARD = ROW + 8

        /** The arrow and the switch at the right of a card, with the space before them. */
        const val CONTROLS = 56
        private const val SIDEBAR = 132
        private const val CONTENT = CARD + PAD * 2
        private const val WIDTH = SIDEBAR + 1 + CONTENT
        private const val MIN_HEIGHT = 240
        private const val MAX_HEIGHT = 440

        /** Height of the top bar. */
        private const val BAR = 34
        private const val TITLE_SCALE = 1.5f
        private const val SEARCH = 170
        private const val TAB = 21
        private const val LINE = 10

        private val RAIL = Color(20, 20, 20)
        private val SURFACE = Color(32, 32, 32)
        private val BORDER = Color(50, 50, 50)
        private val RULE = Color(70, 70, 70)
        private val OUTLINE = Color(92, 92, 92)
        private val FAINT = Color(140, 140, 140)

        private val CHEVRON: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "textures/chevron.png")
        private val GLASS: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "textures/search.png")
        private const val QUARTER_TURN = (PI / 2).toFloat()
    }
}
