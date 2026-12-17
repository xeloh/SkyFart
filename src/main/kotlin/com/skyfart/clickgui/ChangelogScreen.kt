package com.skyfart.clickgui

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.ui.compose.Box
import com.skyfart.ui.compose.Column
import com.skyfart.ui.compose.UiHost
import com.skyfart.ui.compose.at
import com.skyfart.ui.compose.drawBehind
import com.skyfart.ui.compose.offset
import com.skyfart.ui.compose.size
import com.skyfart.ui.compose.watch
import com.skyfart.utils.Colors
import com.skyfart.utils.UpdateChecker
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import java.net.URI

/** What changed in the latest SkyFart release (`/sf changelog`), as written on GitHub. */
object ChangelogScreen : SkyFartScreen(Component.literal("SkyFart Changelog")) {

    private const val PAD = MenuParts.PAD
    private const val WIDTH = 380
    private const val LINE = 11
    private const val BAR = 24

    fun open() {
        UpdateChecker.check()
        SkyFart.openScreen(this)
    }

    private fun openPage(url: String) {
        //? if >=26.3 {
        com.mojang.blaze3d.Blaze3D.openUri(URI(url))
        //?} else {
        /*net.minecraft.util.Util.getPlatform().openUri(URI(url))
        *///?}
    }

    private fun bodyHeight() = (ui.height - 40 - MenuParts.HEADER - BAR - MenuParts.FOOTER).coerceIn(100, 300)

    /** A line of the changelog: its text with color codes, how far it is moved in, and the space above it. */
    internal class Line(val text: String, val indent: Int = 0, val gap: Int = 0)

    /** The parts of Markdown that release notes use: headings, lists, bold text, code and links. */
    internal fun parse(notes: String): List<Line> {
        var code = false
        return notes.replace("\r", "").replace('§', ' ').lines().mapNotNull { raw ->
            val text = raw.trim()
            if (text.startsWith("```")) {
                code = !code
                return@mapNotNull null
            }
            if (code) return@mapNotNull Line("§7${raw.trimEnd()}", 8)
            val heading = text.takeWhile { it == '#' }.length
            when {
                text.isEmpty() -> Line("")
                text.startsWith("<!--") || text.all { it == '-' || it == '*' || it == '_' } -> null
                heading > 0 -> Line("§f§l${inline(text.drop(heading).trim(), "§f§l")}", gap = 4)
                text.startsWith("- ") || text.startsWith("* ") -> {
                    val depth = raw.replace("\t", "    ").takeWhile { it == ' ' }.length / 2
                    Line("§f• §7${inline(text.drop(2), "§7")}", 4 + depth * 8)
                }
                else -> Line("§7${inline(text, "§7")}")
            }
        }
    }

    private val link = Regex("!?\\[([^\\]]*)]\\([^)]*\\)")
    private val bold = Regex("\\*\\*(.+?)\\*\\*|__(.+?)__")
    private val italic = Regex("(?<![*\\w])\\*([^*\\s](?:[^*]*[^*\\s])?)\\*(?![*\\w])")
    private val mono = Regex("`([^`]+)`")

    private fun inline(text: String, color: String): String = text
        .replace(link) { it.groupValues[1] }
        .replace(bold) { "§f§l${it.groupValues[1]}${it.groupValues[2]}§r$color" }
        .replace(italic) { "§o${it.groupValues[1]}§r$color" }
        .replace(mono) { "§f${it.groupValues[1]}§r$color" }

    override val ui: UiHost by lazy {
        UiHost {
            val release = watch { UpdateChecker.latest }
            val problem = watch { UpdateChecker.problem }
            Column {
                MenuParts.Header("SkyFart Changelog", WIDTH) { UpdateChecker.latest?.version.orEmpty() }
                key(release) {
                    ScrollColumn(WIDTH, { bodyHeight() }, scrollbar = true) {
                        when {
                            release == null -> Text(Line(problem ?: "Loading..."))
                            release.notes.isBlank() -> Text(Line("This release has no changelog."))
                            else -> for (line in remember { parse(release.notes) }) Text(line)
                        }
                    }.background(0f) { GuiTheme.background.rgba }
                }
                Box {
                    Button("Open Download Page", 130, 16) { openPage(release?.url ?: UpdateChecker.GITHUB_URL) }.at(PAD, 6)
                    Button("Close", 60, 16) { onClose() }.at(WIDTH - PAD - 60, 6)
                }.size(WIDTH, BAR).background(0f) { GuiTheme.background.rgba }
                MenuParts.Footer(WIDTH)
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - (MenuParts.HEADER + bodyHeight() + BAR + MenuParts.FOOTER)) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun Text(line: Line) {
        val parts = remember(line) { mc.font.split(Component.literal(line.text), WIDTH - PAD * 2 - 6 - line.indent) }
        Box().size(WIDTH, if (line.text.isEmpty()) LINE / 2 else line.gap + parts.size * LINE).drawBehind { graphics ->
            parts.forEachIndexed { index, part -> graphics.text(mc.font, part, x + PAD + line.indent, y + line.gap + 1 + index * LINE, Colors.WHITE.rgba, false) }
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
