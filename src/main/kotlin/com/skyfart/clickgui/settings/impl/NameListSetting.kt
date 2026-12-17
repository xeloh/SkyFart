package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.*
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.LocalRowWidth
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.Button
import com.skyfart.clickgui.ui.components.TextBox
import com.skyfart.clickgui.ui.components.textMiddle
import com.skyfart.ui.compose.*
import com.skyfart.utils.PlayerNames

/**
 * A list of player names, edited with a text box and a remove button per name. Names match ignoring case.
 *
 * The list is replaced on every change rather than modified, so it can be read from any thread.
 */
class NameListSetting(name: String, desc: String) : RenderableSetting<List<String>>(name, desc), Saving {

    override val default: List<String> = emptyList()

    @Volatile
    override var value: List<String> = default

    val names: List<String> get() = value

    operator fun contains(player: String): Boolean = value.any { it.equals(player, ignoreCase = true) }

    /** Returns false if [player] is not a username or is already listed. */
    fun add(player: String): Boolean {
        if (!PlayerNames.isValid(player) || player in this) return false
        value = value + player
        return true
    }

    fun remove(player: String): Boolean {
        val kept = value.filterNot { it.equals(player, ignoreCase = true) }
        return (kept.size != value.size).also { value = kept }
    }

    @Composable
    override fun Content() {
        val rowWidth = LocalRowWidth.current
        val innerWidth = rowWidth - GuiTheme.PADDING * 2
        var typed by remember { mutableStateOf("") }
        val shown = watch { value }
        Column {
            SettingRow(height = LABEL_HEIGHT)
            Box {
                TextBox(typed, { typed = it }, "Player name", 16, filter = { text -> text.filter { it.isLetterOrDigit() || it == '_' } })
                    .size(innerWidth - ADD_WIDTH - 4, BOX_HEIGHT).at(GuiTheme.PADDING, 0)
                Button("Add", ADD_WIDTH, BOX_HEIGHT) { if (add(typed)) typed = "" }
                    .at(rowWidth - GuiTheme.PADDING - ADD_WIDTH, 0)
            }.size(rowWidth, BOX_HEIGHT + 2)
            for (player in shown) key(player) {
                Box {
                    Button("§c✕", 14, 12) { remove(player) }.at(rowWidth - GuiTheme.PADDING - 14, 1)
                }.size(rowWidth, NAME_HEIGHT).drawBehind { graphics ->
                    graphics.textMiddle(player, x + GuiTheme.PADDING + 4, y, bottom)
                }
            }
        }
    }

    override fun write(gson: Gson): JsonElement = JsonArray().apply { value.forEach(::add) }

    override fun read(element: JsonElement, gson: Gson) {
        value = element.asJsonArray.map { it.asString }.filter(PlayerNames::isValid).distinctBy { it.lowercase() }
    }

    private companion object {
        const val LABEL_HEIGHT = 17
        const val BOX_HEIGHT = 18
        const val ADD_WIDTH = 30
        const val NAME_HEIGHT = 14
    }
}
