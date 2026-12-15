package com.skyfart.features.impl.customize

import androidx.compose.runtime.*
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.SkyFartScreen
import com.skyfart.clickgui.blend
import com.skyfart.clickgui.ui.MenuParts
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.SWITCH_HEIGHT
import com.skyfart.clickgui.ui.components.ScrollColumn
import com.skyfart.clickgui.ui.components.Switch
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.background
import com.skyfart.clickgui.ui.components.dropShadow
import com.skyfart.clickgui.ui.components.ellipsized
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.clickgui.ui.components.tooltip
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.features.impl.render.SkyBlockTextures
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
import com.skyfart.utils.render.hollowFill
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * The item customizer (`/sf customize`), for the item in your hand: another vanilla item type, a player head texture
 * and, for leather armor, a SkyBlock dye picked from the dyes' own icons. Changes show at once and are saved.
 */
object CustomizeScreen : SkyFartScreen(Component.literal("Customize Item")) {

    private const val WIDTH = 316
    private const val PAD = MenuParts.PAD
    private const val INNER = WIDTH - PAD * 2
    private const val ITEM_ROW = 30
    private const val SWITCH_ROW = 18
    private const val FOOTER = 24
    private const val FIELD = 18
    private const val HINT = 12
    private const val BUTTON = 42
    private const val GAP = 4
    private const val CELL = 20
    private const val COLUMNS = INNER / CELL

    /** The held item when the menu opened (the hand cannot change while it is open). */
    private var target by mutableStateOf(ItemStack.EMPTY)

    private var typeText by mutableStateOf("")
    private var skullText by mutableStateOf("")
    private var hexText by mutableStateOf("")
    private var dyeSearch by mutableStateOf("")
    private var status by mutableStateOf("")

    /** *Apply to All of This Type*: edits go to every item with the held item's SkyBlock id. Off by default. */
    private var allOfType by mutableStateOf(false)

    /** *Override SkyBlock Texture* for the item being edited; on for new edits. */
    private var overrideTexture by mutableStateOf(true)

    private val itemIds: List<String> by lazy { BuiltInRegistries.ITEM.keySet().map { it.toString() }.filter { it != "minecraft:air" }.sorted() }

    /** SkyBlock ids, then vanilla ones; only vanilla ones after `minecraft:`. An empty box starts with the held item. */
    private val typeCompleter = Completer { typed ->
        when {
            typed.isBlank() -> listOfNotNull(CustomItems.idsOf(target).id?.takeIf { SkyBlockItems.find(it) != null }, BuiltInRegistries.ITEM.getKey(target.item).toString())
            ':' in typed -> itemIds
            else -> SkyBlockItems.ids + itemIds
        }
    }
    private val dyeCompleter = Completer { SkyBlockDyes.all.map { it.name } }
    private val hexCompleter = Completer { SkyBlockDyes.all.map { it.hexText }.distinct() }

    /** Where edits go: this exact item (its uuid), or its whole type when [allOfType]. Null: nothing to bind to. */
    private fun editKey(): String? = if (target.isEmpty) null else CustomItems.keyFor(target, allOfType)

    /** The entry being edited, if it exists. */
    private fun current(): CustomItems.Custom? = editKey()?.let(CustomItems::get)

    fun open() = SkyFart.openScreen(this)

    private fun panelHeight() = (ui.height - 40).coerceIn(160, 380)

    override val ui: UiHost by lazy {
        UiHost {
            Column {
                MenuParts.Header("Customize Item", WIDTH)
                ItemRow()
                ScrollColumn(WIDTH, { panelHeight() - MenuParts.HEADER - ITEM_ROW - FOOTER - MenuParts.FOOTER }) {
                    TexturesRow()
                    val editing = watch { editKey() }
                    if (target.isEmpty) {
                        Hint("Hold an item, then run /sf customize to change its look.")
                    } else {
                        ScopeRow()
                        if (editing == null) {
                            val ids = CustomItems.idsOf(target)
                            Hint(
                                if (ids.id == null) "§cNot a SkyBlock item, so it cannot be customized."
                                else "§cNo SkyBlock UUID: turn this on to change every ${ids.id}."
                            )
                        } else key(editing) {
                            TypeSection()
                            SkullSection()
                            if (CustomItems.isLeatherArmor(target)) DyeSection()
                        }
                    }
                    SavedSection()
                }.background(0f) { GuiTheme.background.rgba }
                Footer()
            }
                .offset({ (ui.width - WIDTH) / 2 }, { (ui.height - panelHeight()) / 2 })
                .dropShadow()
        }
    }

    /** The held item as it looks now, its name, and its SkyBlock id and UUID (in full in the tooltip). */
    @Composable
    private fun ItemRow() {
        val ids = CustomItems.idsOf(target)
        Box().size(WIDTH, ITEM_ROW).background(0f) { GuiTheme.background.rgba }
            .tooltip(if (target.isEmpty) "" else "ID: ${ids.id ?: "none"}\nUUID: ${ids.uuid ?: "none"}")
            .drawBehind { graphics ->
                if (target.isEmpty) {
                    graphics.textMiddle("§7No item in your hand.", x + PAD + 2, y, bottom, GuiTheme.disabledText.rgba)
                    return@drawBehind
                }
                graphics.item(CustomItems.apply(target), x + PAD + 2, y + (ITEM_ROW - 16) / 2)
                val textX = x + PAD + 26
                val room = INNER - 26
                graphics.textMiddle(ellipsized(target.hoverName.string, room), textX, y + 3, y + 15, Colors.WHITE.rgba)
                val uuid = ids.uuid?.let { "${it.take(8)}…" } ?: "no UUID"
                graphics.textMiddle(ellipsized("§8${ids.id ?: "not a SkyBlock item"} · $uuid", room), textX, y + 15, y + 27, GuiTheme.disabledText.rgba)
            }
    }

    @Composable
    private fun ScopeRow() {
        if (CustomItems.idsOf(target).id == null) return
        SwitchRow("Apply to All of This Type", "Off: only this exact item (its UUID) changes. On: every item with this SkyBlock id changes.", { allOfType }) {
            allOfType = !allOfType
            loadFields()
        }
    }

    /** Clean View's *No SkyBlock Textures*, for every item; the same setting as in the ClickGUI. */
    @Composable
    private fun TexturesRow() {
        SwitchRow("${SkyBlockTextures.NAME} (All Items)", "Items you have not customized look like their vanilla Minecraft item. Items that are only paper underneath keep their texture. The same setting as in the ClickGUI under Clean View; it works even while Clean View is off.", { SkyBlockTextures.disabled }) {
            SkyBlockTextures.toggle()
            status = "§aSaved."
        }
    }

    @Composable
    private fun TypeSection() {
        val shown = watch { current()?.let { it.skyBlockId ?: it.type } }
        Section("Item Type", shown?.removePrefix("minecraft:").orEmpty())
        FieldRow(typeText, { typeText = it }, "Item ID, Tab to complete", 64, ::applyType, {
            typeText = ""
            edit(::clearType)
        }, typeCompleter::next, remember(typeText) { typeCompleter.rest(typeText) })
        Hint("Example: HYPERION, WARDEN_HELMET, or minecraft:diamond_sword")
        SwitchRow("Override SkyBlock Texture", "On: shows the plain vanilla item. Off: shows Hypixel's texture, of the SkyBlock item you entered or else of the held item.", { overrideTexture }) {
            overrideTexture = !overrideTexture
            if (current() != null) edit {}
        }
    }

    @Composable
    private fun SkullSection() {
        val set = watch { current()?.skull != null }
        Section("Head Texture", if (set) "custom head" else "")
        FieldRow(skullText, { skullText = it }, "Texture value, URL or hash", 2048, {
            val value = CustomItems.skullValue(skullText)
            if (value == null) status = "§cNot a texture value, skin URL or hash."
            else edit { it.skull = value }
        }, {
            skullText = ""
            edit { it.skull = null }
        }, { text, _ -> if (text.isEmpty()) current()?.skull ?: CustomItems.skullOf(target) else null })
        Hint("Paste a Base64 texture value, skin URL, or texture hash")
    }

    @Composable
    private fun DyeSection() {
        val dyeName = watch { current()?.dyeName }
        val color = watch { current()?.dye }
        Section("Armor Dye", dyeName ?: color?.let { "#%06X".format(it) }.orEmpty())
        FieldRow(hexText, { hexText = it }, "Custom color", 7, {
            val rgb = hexText.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
            if (rgb == null) status = "§cUse a 6-digit hex color, like #E7413C."
            else edit { it.dye = rgb; it.dyeName = null }
        }, {
            hexText = ""
            edit { it.dye = null; it.dyeName = null }
        }, hexCompleter::next)
        Hint("Example: #E7413C, or pick a dye below")
        Box {
            TextBox(
                dyeSearch, { dyeSearch = it }, placeholder = "Search ${SkyBlockDyes.all.size} dyes", maxLength = 24,
                onTab = dyeCompleter::next, suggestion = remember(dyeSearch) { dyeCompleter.rest(dyeSearch) },
            ).size(INNER, FIELD).at(PAD, 2)
        }.size(WIDTH, FIELD + 6)
        val query = dyeSearch.trim().lowercase()
        val dyes = SkyBlockDyes.all.filter { query.isEmpty() || query in it.name.lowercase() || query in it.hexText.lowercase() }
        if (dyes.isEmpty()) Hint("No dye matches \"$query\".")
        for (row in dyes.chunked(COLUMNS)) key(row.first().name) {
            Row {
                Box().size(PAD + (INNER - COLUMNS * CELL) / 2, CELL)
                for (dye in row) key(dye.name) { DyeCell(dye, dye.name == dyeName) }
            }
        }
    }

    @Composable
    private fun DyeCell(dye: SkyBlockDyes.Dye, selected: Boolean) {
        val hover = rememberHover()
        Box()
            .size(CELL, CELL)
            .hoverable(hover)
            .clickable { edit { it.dyeName = dye.name; it.dye = null } }
            .tooltip("${dye.name} Dye\n§7" + if (dye.animated) "Animated" else dye.hexText, 100)
            .drawBehind { graphics ->
                if (selected) graphics.hollowFill(x, y, CELL, CELL, 1, Colors.WHITE)
                val strength = if (selected) 1f else hover.value
                if (strength > 0f) graphics.fill(x + 1, y + 1, right - 1, bottom - 1, blend(GuiTheme.background.rgba, GuiTheme.surface.rgba, strength))
                graphics.item(dye.icon, x + 2, y + 2)
            }
    }

    /** Every saved override, removable one by one. */
    @Composable
    private fun SavedSection() {
        val saved = watch { CustomItems.entries.entries.map { it.key to it.value.label } }
        Section("Saved Items", "${saved.size}")
        if (saved.isEmpty()) Hint("None yet.")
        for ((entryKey, label) in saved) key(entryKey) { SavedRow(entryKey, label) }
    }

    /**
     * One saved override. A function of its own, because an early `return@key` inside Compose's inline `key { }`
     * compiles to a call to a method named `<anonymous>`, and the JVM then refuses to load this class.
     */
    @Composable
    private fun SavedRow(entryKey: String, label: String) {
        val custom = CustomItems.get(entryKey) ?: return
        val parts = listOfNotNull(
            custom.skyBlockId ?: custom.type?.removePrefix("minecraft:"),
            custom.skull?.takeIf { custom.skyBlockId == null }?.let { "head texture" },
            custom.dyeName?.let { "$it dye" } ?: custom.dye?.let { "dye #%06X".format(it) },
        ).joinToString(", ")
        val scope = if (entryKey.startsWith("type:")) "§eall §8· " else ""
        Box {
            Button("Remove", BUTTON, 16) {
                CustomItems.remove(entryKey)
                loadFields()
                status = "§aRemoved $label."
            }.at(WIDTH - PAD - BUTTON, 4)
        }.size(WIDTH, 24).tooltip(entryKey).drawBehind { graphics ->
            val room = INNER - BUTTON - 8
            graphics.textMiddle(ellipsized(label, room), x + PAD + 2, y + 1, y + 13, Colors.WHITE.rgba)
            graphics.textMiddle(ellipsized("$scope§8$parts", room), x + PAD + 2, y + 12, bottom, GuiTheme.disabledText.rgba)
        }
    }

    @Composable
    private fun Footer() {
        Box {
            Button("Reset Item", 64, FIELD) {
                val key = editKey()
                status = when {
                    key == null -> "§7Hold a SkyBlock item first."
                    CustomItems.remove(key) -> "§aReset."
                    else -> "§7Nothing to reset."
                }
                loadFields()
            }.at(WIDTH - PAD - 64 - GAP - 54, 4)
            Button("Clear All", 54, FIELD) {
                val cleared = CustomItems.clearAll()
                status = "§aCleared $cleared item${if (cleared == 1) "" else "s"}."
                loadFields()
            }.at(WIDTH - PAD - 54, 4)
        }
            .size(WIDTH, FOOTER)
            .drawBehind { graphics ->
                graphics.fill(x, y, right, bottom, GuiTheme.background.rgba)
                graphics.fill(x + PAD, y, right - PAD, y + 1, GuiTheme.surface.rgba)
                val shown = ellipsized(status.ifEmpty { "§8Only you see these changes." }, INNER - 64 - 54 - GAP * 3)
                graphics.textMiddle(shown, x + PAD + 2, y + 4, y + 4 + FIELD, GuiTheme.disabledText.rgba)
            }
        MenuParts.Footer(WIDTH)
    }

    /** A title with a divider below it, and what is set now on the right. */
    @Composable
    private fun Section(title: String, note: String = "") {
        Box { MenuParts.Label(title, INNER, if (note.isEmpty()) "" else "§7$note").at(PAD, 4) }.size(WIDTH, MenuParts.LABEL + 6)
    }

    /** A small grey line under a text box. */
    @Composable
    private fun Hint(text: String) {
        Box().size(WIDTH, HINT).drawBehind { graphics ->
            graphics.textMiddle(ellipsized("§7$text", INNER - 4), x + PAD + 2, y, bottom, GuiTheme.disabledText.rgba)
        }
    }

    @Composable
    private fun SwitchRow(label: String, tip: String, isOn: () -> Boolean, onClick: () -> Unit) {
        val on = watch { isOn() }
        Box { Switch(on) { onClick() }.at(WIDTH - PAD - 24, (SWITCH_ROW - SWITCH_HEIGHT) / 2) }
            .size(WIDTH, SWITCH_ROW).tooltip(tip).drawBehind { graphics ->
                graphics.textMiddle(label, x + PAD + 2, y, bottom, if (on) Colors.WHITE.rgba else GuiTheme.disabledText.rgba)
            }
    }

    /** A text field (Enter applies, Tab completes) with Apply and Clear buttons. */
    @Composable
    private fun FieldRow(
        value: String, onChange: (String) -> Unit, placeholder: String, maxLength: Int, apply: () -> Unit, clear: () -> Unit,
        onTab: ((text: String, backwards: Boolean) -> String?)? = null, suggestion: String? = null,
    ) {
        Box {
            TextBox(value, onChange, placeholder = placeholder, maxLength = maxLength, onTab = onTab, onEnter = apply, suggestion = suggestion)
                .size(INNER - (BUTTON + GAP) * 2, FIELD).at(PAD, 2)
            Button("Apply", BUTTON, FIELD) { apply() }.at(WIDTH - PAD - BUTTON * 2 - GAP, 2)
            Button("Clear", BUTTON, FIELD) { clear() }.at(WIDTH - PAD - BUTTON, 2)
        }.size(WIDTH, FIELD + 3)
    }

    /** A SkyBlock id brings its vanilla item, head texture and leather color; a vanilla id only changes the type. */
    private fun applyType() {
        val look = if (':' in typeText) null else SkyBlockItems.find(typeText)
        val item = CustomItems.itemFor(look?.type ?: typeText)
        if (item == null) {
            status = "§cNo item called \"${typeText.trim()}\"."
            return
        }
        val type = BuiltInRegistries.ITEM.getKey(item).toString()
        typeText = look?.id ?: type
        if (look != null) overrideTexture = !look.needsModel
        edit {
            clearType(it)
            it.type = type
            if (look == null) return@edit
            it.skyBlockId = look.id
            it.model = look.model
            it.skull = look.skull?.let(CustomItems::skullValue)
            it.dye = look.color
            it.dyeName = null
        }
        if (look?.needsModel == true) status = "§aSaved. It only has a SkyBlock texture, so that is kept."
        hexText = current()?.dye?.let { "#%06X".format(it) }.orEmpty()
    }

    /** Removes the item type, and the head texture and color that came with a SkyBlock id. */
    private fun clearType(custom: CustomItems.Custom) {
        custom.type = null
        if (custom.skyBlockId == null) return
        custom.skyBlockId = null
        custom.model = null
        custom.skull = null
        custom.dye = null
        custom.dyeName = null
    }

    private fun edit(change: (CustomItems.Custom) -> Unit) {
        val key = editKey() ?: return
        val custom = CustomItems.edit(key, target.hoverName.string)
        change(custom)
        custom.overrideTexture = overrideTexture
        CustomItems.changed(key)
        status = "§aSaved."
    }

    /** Shows what is saved for the item (or type) being edited. */
    private fun loadFields() {
        val custom = current()
        typeText = custom?.let { it.skyBlockId ?: it.type }.orEmpty()
        skullText = ""
        hexText = custom?.dye?.let { "#%06X".format(it) }.orEmpty()
        overrideTexture = custom?.overrideTexture ?: true
    }

    override fun init() {
        super.init()
        target = mc.player?.mainHandItem?.copy() ?: ItemStack.EMPTY
        allOfType = false
        dyeSearch = ""
        status = ""
        loadFields()
        ui.scale = ClickGUIModule.clickGuiScale / mc.window.guiScale
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        ui.render(graphics, width, height, mouseX, mouseY)
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
    }
}
