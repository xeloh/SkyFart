package com.skyfart.dev

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.hoverTint
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.Row
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The developer menu (`/sf dev`): the location to pretend and the test menus, then the simulator, test alerts and items, then the packet monitor. */
object DevScreen : SkyFartScreen(Component.literal("Developer Tools")) {

    private const val PAD = MenuParts.PAD
    private const val LEFT = 184
    private const val MIDDLE = 228
    private const val RIGHT = 206
    private const val WIDTH = LEFT + MIDDLE + RIGHT + PAD * 4
    private const val BODY = 300
    private const val BUTTON = 16
    private const val LINE = 11

    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

    fun open() = SkyFart.openScreen(this)

    private fun bodyHeight() = (ui.height - 40 - MenuParts.HEADER - MenuParts.FOOTER).coerceIn(120, BODY)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Developer Tools", WIDTH)
                ScrollColumn(WIDTH, { bodyHeight() }) {
                    Row(PAD) {
                        Column {
                            MenuParts.Label("Location", LEFT, "singleplayer only")
                            Locations()
                            MenuParts.Label("Test Menus", LEFT, "singleplayer only")
                            Mocks()
                        }
                        Column {
                            MenuParts.Label("Simulator", MIDDLE, watch { Simulator.status })
                            Runs()
                            MenuParts.Label("Simulate Alert", MIDDLE, "singleplayer only")
                            Alerts()
                            MenuParts.Label("Test Items", MIDDLE, "singleplayer only")
                            Items()
                        }
                        Column {
                            MenuParts.Label("Outbound Packets", RIGHT)
                            Toggle("Log SkyFart's Packets", "Prints every packet a SkyFart feature sends in chat and lists it below.", { PacketMonitor.log }) { PacketMonitor.log = it }
                            Toggle("List The Game's Packets Too", "Also lists what Minecraft itself sends (clicks, commands, ...), without movement.", { PacketMonitor.logVanilla }) { PacketMonitor.logVanilla = it }
                            Toggle("Mask Outbound Actions", "Dry run: commands, messages, menu clicks and key presses made by SkyFart are stopped and only printed in chat. Your own still work.", { PacketMonitor.mask }) { PacketMonitor.mask = it }
                            Packets()
                        }
                    }.offset({ PAD })
                }.background(0f) { GuiTheme.background.rgba }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - (MenuParts.HEADER + bodyHeight() + MenuParts.FOOTER)) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun Locations() {
        val rows = remember {
            val all = DevTools.Location.entries
            listOf(
                listOf(DevTools.Location.REAL, DevTools.Location.GARDEN),
                all.filter { it.name.startsWith("F") },
                all.filter { it.name.startsWith("M") },
                all.filter { it.tier > 0 },
            )
        }
        Gap()
        for (row in rows) ButtonRow(row, { it.label }, { DevTools.picked == it }) { DevTools.picked = it }
        Gap()
    }

    @Composable
    private fun Mocks() {
        Gap()
        ButtonRow(listOf(MockMenus.Mock.SIMULATOR), { it.label }, { false }) { MockMenus.open(it) }
        for (row in (MockMenus.Mock.entries - MockMenus.Mock.SIMULATOR).chunked(3)) ButtonRow(row, { it.label }, { false }) { MockMenus.open(it) }
    }

    @Composable
    private fun Runs() {
        Gap()
        ButtonRow(listOf(Simulator.Run.F4, Simulator.Run.F6, Simulator.Run.F7, Simulator.Run.T5), { it.label }, { Simulator.run == it }, MIDDLE) { begin(it) }
        ButtonRow(listOf(Simulator.Run.M4, Simulator.Run.M6, Simulator.Run.M7, Simulator.Run.DEVICES), { it.label }, { Simulator.run == it }, MIDDLE) { begin(it) }
        ButtonRow(listOf("Next Phase", "Stop", "Map Folder"), { it }, { false }, MIDDLE) {
            when (it) {
                "Next Phase" -> Simulator.next()
                "Stop" -> Simulator.stop()
                else -> openFolder()
            }
        }
    }

    /** Where map files for the simulator go. */
    private fun openFolder() {
        //? if >=26.3 {
        com.mojang.blaze3d.Blaze3D.openPath(Schematics.folder.toPath())
        //?} else {
        /*net.minecraft.util.Util.getPlatform().openPath(Schematics.folder.toPath())
        *///?}
    }

    /** The menu closes, so you can see the run. */
    private fun begin(run: Simulator.Run) {
        onClose()
        Simulator.start(run)
    }

    @Composable
    private fun Alerts() {
        Gap()
        for (row in TestAlerts.Alert.entries.chunked(3)) ButtonRow(row, { it.label }, { false }, MIDDLE) {
            onClose()
            TestAlerts.simulate(it)
        }
    }

    @Composable
    private fun Items() {
        Gap()
        for (row in TestItems.TestItem.entries.chunked(3)) ButtonRow(row, { it.label.removePrefix("Energy ") }, { false }, MIDDLE) { TestItems.give(it) }
    }

    /** One line of equally wide buttons over one of the left columns. */
    @Composable
    private fun <T> ButtonRow(entries: List<T>, label: (T) -> String, selected: (T) -> Boolean, column: Int = LEFT, onClick: (T) -> Unit) {
        val width = (column - 4 * (entries.size - 1)) / entries.size
        Row(4) {
            for (entry in entries) key(entry) {
                val on = watch { selected(entry) }
                Button(
                    label(entry), width, BUTTON,
                    textColor = if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba,
                    fill = { hover -> if (on) GuiTheme.switchFill.rgba else GuiTheme.surface.hoverTint(hover) },
                ) { onClick(entry) }
            }
        }
        Gap()
    }

    @Composable
    private fun Gap() {
        Box().size(LEFT, 4)
    }

    @Composable
    private fun Toggle(title: String, description: String, value: () -> Boolean, set: (Boolean) -> Unit) {
        val on = watch(value)
        Box {
            Switch(on) {
                set(!on)
                DevTools.save()
            }.at(RIGHT - 24, 2)
        }.size(RIGHT, SWITCH_HEIGHT + 4).tooltip(description).drawBehind { graphics ->
            graphics.textMiddle(title, x + 2, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
        }
    }

    @Composable
    private fun Packets() {
        Box { Button("Clear", 40, 14) { PacketMonitor.clear() }.at(RIGHT - 40, 3) }.size(RIGHT, 20).drawBehind { graphics ->
            graphics.textMiddle("§8Newest first", x + 2, y, bottom)
        }
        Box().size(RIGHT, 156).background { GuiTheme.surface.rgba }.drawBehind { graphics ->
            val entries = PacketMonitor.recent.asReversed()
            if (entries.isEmpty()) graphics.textMiddle("§7Nothing yet.", x + 6, y + 3, y + 3 + LINE)
            for ((index, entry) in entries.take((height - 6) / LINE).withIndex()) {
                val top = y + 3 + index * LINE
                val origin = when {
                    entry.masked -> "§emasked §f${entry.origin}"
                    entry.origin != null -> "§f${entry.origin}"
                    else -> "§8Minecraft"
                }
                val detail = if (entry.detail.isEmpty()) "" else " §8${entry.detail}"
                graphics.textMiddle(ellipsized("§8${clock.format(Instant.ofEpochMilli(entry.time))} $origin §7${entry.packet}$detail", RIGHT - 12), x + 6, top, top + LINE)
            }
        }
    }

    override fun init() {
        super.init()
        ui.scale = minOf(ClickGUIModule.clickGuiScale / mc.window.guiScale, width / (WIDTH + 16f))
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }
}
