package com.skyfart.features.impl.customize

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.features.impl.render.ClickGUIModule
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
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * The item customizer (`/sf customize`), for the item in your hand: another vanilla item type, a player head texture
 * and, for leather armor, a SkyBlock dye from a searchable grid. Changes show at once and are saved.
 */
object CustomizeScreen : SkyFartScreen(Component.literal("Customize Item")) {

    private const val WIDTH = 330
    private const val PAD = MenuParts.PAD
    private const val ITEM_ROW = 34
    private const val FOOTER = 26
    private const val FIELD = 18
    private const val LINE = 14
    private const val COLUMNS = 3
    private const val CELL_HEIGHT = 22

    /** The held item when the menu opened (the hand cannot change while it is open). */
    private var target: ItemStack = ItemStack.EMPTY

    private var typeText by mutableStateOf("")
    private var skullText by mutableStateOf("")
    private var hexText by mutableStateOf("")
    private var dyeSearch by mutableStateOf("")
    private var status by mutableStateOf("")

    fun open() = SkyFart.openScreen(this)

    private fun panelHeight() = (ui.height - 40).coerceIn(160, 400)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Customize Item", WIDTH) { "§7${CustomItems.entries.size} saved" }
                ItemRow()
                ScrollColumn(WIDTH, { panelHeight() - MenuParts.HEADER - ITEM_ROW - FOOTER }) {
                    if (target.isEmpty) {
                        Note("Hold an item, then run /sf customize.")
                    } else {
                        TypeSection()
                        SkullSection()
                        DyeSection()
                    }
                }.background(0f) { GuiTheme.background.rgba }
                Footer()
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - panelHeight()) / 2 })
                .dropShadow()
        }
    }

    @Composable
    private fun ItemRow() {
        Box().size(WIDTH, ITEM_ROW).background(0f) { GuiTheme.background.rgba }.drawBehind { graphics ->
            graphics.fill(x + PAD, bottom - 1, right - PAD, bottom, GuiTheme.surface.rgba)
            if (target.isEmpty) {
                graphics.textMiddle("§7No item in your hand.", x + PAD, y, bottom, GuiTheme.disabledText.rgba)
                return@drawBehind
            }
            graphics.item(CustomItems.apply(target), x + PAD, y + (ITEM_ROW - 16) / 2)
            val name = target.hoverName.string
            graphics.textMiddle(name, x + PAD + 22, y + 2, y + ITEM_ROW / 2 + 1, Colors.WHITE.rgba)
            graphics.textMiddle(boundText(), x + PAD + 22, y + ITEM_ROW / 2 - 1, bottom - 2, GuiTheme.disabledText.rgba)
        }
    }

    private fun boundText(): String {
        val key = CustomItems.keyOf(target) ?: return ""
        return when {
            key.startsWith("uuid:") -> "§8Bound to this exact item (UUID ${key.removePrefix("uuid:").take(8)}…)"
            key.startsWith("id:") -> "§8Bound to every ${key.removePrefix("id:")} (no UUID)"
            else -> "§8Bound to every ${key.removePrefix("item:minecraft:")}"
        }
    }

    @Composable
    private fun TypeSection() {
        Section("Item Type")
        val current = watch { CustomItems.get(target)?.type }
        FieldRow(typeText, { typeText = it }, "e.g. diamond_sword or golden_helmet", 64, {
            val item = CustomItems.itemFor(typeText)
            if (item == null) status = "§cNo item called \"${typeText.trim()}\"."
            else edit { it.type = BuiltInRegistries.ITEM.getKey(item).toString() }
        }) { edit { it.type = null } }
        Note(if (current != null) "Shown as §f${current.removePrefix("minecraft:")}§7." else "Shown as itself.")
    }

    @Composable
    private fun SkullSection() {
        Section("Head Texture")
        val current = watch { CustomItems.get(target)?.skull != null }
        FieldRow(skullText, { skullText = it }, "Base64 value, skin URL or texture hash", 2048, {
            val value = CustomItems.skullValue(skullText)
            if (value == null) status = "§cNot a texture value, skin URL or hash."
            else edit { it.skull = value }
        }) { edit { it.skull = null } }
        Note(if (current) "A custom head texture is set." else "Turns the item into a player head with this skin.")
    }

    @Composable
    private fun DyeSection() {
        Section("Dye")
        val dyeable = watch { CustomItems.dyeable(CustomItems.apply(target)) }
        if (!dyeable) {
            Note("Dyes color leather armor. Set Item Type to a leather piece")
            Note("(e.g. leather_chestplate) to dye any armor.")
            return
        }
        val selectedName = watch { CustomItems.get(target)?.dyeName }
        val selectedHex = watch { CustomItems.get(target)?.dye }
        FieldRow(hexText, { hexText = it }, "Custom color, e.g. #E7413C", 7, {
            val rgb = hexText.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
            if (rgb == null) status = "§cUse a 6-digit hex color, like #E7413C."
            else edit { it.dye = rgb; it.dyeName = null }
        }) { edit { it.dye = null; it.dyeName = null } }
        Note(
            when {
                selectedName != null -> "Dyed with §f$selectedName§7."
                selectedHex != null -> "Dyed §f#%06X§7.".format(selectedHex)
                else -> "Not dyed. Click a dye below to apply it."
            }
        )
        Box {
            TextBox(dyeSearch, { dyeSearch = it }, placeholder = "Search ${SkyBlockDyes.all.size} dyes...", maxLength = 24)
                .size(WIDTH - PAD * 2, FIELD).at(PAD, 2)
        }.size(WIDTH, FIELD + 6)
        val query = dyeSearch.trim().lowercase()
        val dyes = SkyBlockDyes.all.filter { query.isEmpty() || query in it.name.lowercase() || query in it.hexText.lowercase() }
        if (dyes.isEmpty()) Note("No dye matches \"$query\".")
        for (row in dyes.chunked(COLUMNS)) key(row.first().name) {
            Row {
                Box().size(PAD, CELL_HEIGHT)
                for (dye in row) key(dye.name) { DyeCell(dye, dye.name == selectedName) }
            }
        }
    }

    @Composable
    private fun DyeCell(dye: SkyBlockDyes.Dye, selected: Boolean) {
        val width = (WIDTH - PAD * 2) / COLUMNS
        val hover = rememberHover()
        Box()
            .size(width, CELL_HEIGHT)
            .hoverable(hover)
            .clickable { edit { it.dyeName = dye.name; it.dye = null } }
            .tooltip(if (dye.animated) "${dye.name} Dye: animated, ${dye.hexText} to #%06X".format(dye.hex2) else "${dye.name} Dye: ${dye.hexText}")
            .drawBehind { graphics ->
                if (hover.value > 0f || selected) {
                    val strength = if (selected) 1f else hover.value
                    graphics.fill(x + 1, y + 1, right - 1, bottom - 1, blend(GuiTheme.background.rgba, GuiTheme.enabledRow.rgba, strength))
                }
                val color = 0xFF000000.toInt() or SkyBlockDyes.colorNow(dye)
                val sx = x + 4
                val sy = y + (CELL_HEIGHT - 14) / 2
                graphics.fill(sx - 1, sy - 1, sx + 15, sy + 15, if (selected) Colors.WHITE.rgba else 0xFF000000.toInt())
                graphics.fill(sx, sy, sx + 14, sy + 14, color)
                graphics.textMiddle(dye.name, sx + 19, y + 1, y + CELL_HEIGHT / 2 + 1, if (selected) Colors.WHITE.rgba else 0xFFDDDDDD.toInt())
                val hex = if (dye.animated) "§8animated" else "§8${dye.hexText}"
                graphics.textMiddle(hex, sx + 19, y + CELL_HEIGHT / 2 - 1, bottom - 1, GuiTheme.disabledText.rgba)
            }
    }

    @Composable
    private fun Footer() {
        val count = watch { CustomItems.entries.size }
        Box {
            Button("Reset Item", 76, 18) {
                status = if (CustomItems.reset(target)) "§aThis item looks like itself again." else "§7This item has no changes."
            }.at(WIDTH - PAD - 76 - 6 - 84, 3)
            Button("Clear All ($count)", 84, 18) {
                val cleared = CustomItems.clearAll()
                status = "§aCleared $cleared customized item${if (cleared == 1) "" else "s"}."
            }.at(WIDTH - PAD - 84, 3)
        }
            .size(WIDTH, FOOTER)
            .drawBehind { graphics ->
                graphics.fill(x, y, right, bottom, GuiTheme.background.rgba)
                val shown = status.ifEmpty { "§8Only you see these changes." }
                graphics.textMiddle(shown, x + PAD, y, bottom, GuiTheme.disabledText.rgba)
            }
        MenuParts.Footer(WIDTH)
    }

    @Composable
    private fun Section(title: String) {
        Box { MenuParts.Label(title, WIDTH - PAD * 2).at(PAD, 2) }.size(WIDTH, MenuParts.LABEL + 4)
    }

    @Composable
    private fun Note(text: String) {
        Box().size(WIDTH, LINE).drawBehind { graphics ->
            graphics.textMiddle("§7$text", x + PAD + 2, y, bottom, GuiTheme.disabledText.rgba)
        }
    }

    /** A text field with Apply and Clear buttons. */
    @Composable
    private fun FieldRow(value: String, onChange: (String) -> Unit, placeholder: String, maxLength: Int, apply: () -> Unit, clear: () -> Unit) {
        val buttons = 46
        Box {
            TextBox(value, onChange, placeholder = placeholder, maxLength = maxLength)
                .size(WIDTH - PAD * 2 - (buttons + 4) * 2, FIELD).at(PAD, 2)
            Button("Apply", buttons, FIELD) { apply() }.at(WIDTH - PAD - buttons * 2 - 4, 2)
            Button("Clear", buttons, FIELD) { clear() }.at(WIDTH - PAD - buttons, 2)
        }.size(WIDTH, FIELD + 4)
    }

    private fun edit(change: (CustomItems.Custom) -> Unit) {
        val custom = CustomItems.edit(target) ?: return
        change(custom)
        CustomItems.changed(target)
        status = "§aSaved."
    }

    override fun init() {
        super.init()
        target = mc.player?.mainHandItem?.copy() ?: ItemStack.EMPTY
        val custom = CustomItems.get(target)
        typeText = custom?.type?.removePrefix("minecraft:") ?: ""
        skullText = ""
        hexText = custom?.dye?.let { "#%06X".format(it) } ?: ""
        dyeSearch = ""
        status = ""
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }
}
