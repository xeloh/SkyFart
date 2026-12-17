package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.MapSetting
import com.skyfart.events.MessageEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors
import com.skyfart.utils.alert
import com.skyfart.utils.itemId
import com.skyfart.utils.loreString
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.Island
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.LocationUtils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

/**
 * Counts Kuudra Keys in the inventory, plus those in the sack. The sack's content is only known from what the game shows:
 * the sack's menu when you open it, and the `[Sacks]` chat messages after that.
 *
 * The warning about a missing key follows VolcAddons (MIT, Copyright (c) 2023 Allen Zheng); see THIRD_PARTY_NOTICES.md.
 */
object KuudraKeys : Module(
    name = "Remaining Kuudra Keys",
    category = Category.KUUDRA,
    description = "Shows how many Kuudra Keys you have left, in your inventory and your sack. Open the sack once so it can be counted."
) {
    private val onlyOwned by BooleanSetting("Only Owned", true, desc = "Leaves out tiers you have no key for.")
    private val crimsonIsle by BooleanSetting("On Crimson Isle", true, desc = "Also shows the keys on the Crimson Isle, not only in Kuudra.")
    private val missingAlert by BooleanSetting("Missing Key Alert", true, desc = "Title at the start of a run you have no key for.")
    private val hud by HUD("Kuudra Keys HUD", "Your keys per tier.", example = {
        drawKeys(listOf(Key.BURNING to 3, Key.INFERNAL to 12))
    }) {
        val shown = KuudraUtils.inKuudra || (crimsonIsle && LocationUtils.isCurrentArea(Island.CrimsonIsle))
        if (shown) drawKeys(Key.entries.map { it to total(it) }.filter { !onlyOwned || it.second > 0 })
    }

    private var sack by MapSetting("Sack Keys", mutableMapOf<String, Int>())

    private enum class Key(val id: String, val itemName: String, val label: String) {
        BASIC("KUUDRA_TIER_KEY", "Kuudra Key", "§aBasic"),
        HOT("KUUDRA_HOT_TIER_KEY", "Hot Kuudra Key", "§9Hot"),
        BURNING("KUUDRA_BURNING_TIER_KEY", "Burning Kuudra Key", "§5Burning"),
        FIERY("KUUDRA_FIERY_TIER_KEY", "Fiery Kuudra Key", "§6Fiery"),
        INFERNAL("KUUDRA_INFERNAL_TIER_KEY", "Infernal Kuudra Key", "§dInfernal"),
    }

    private val storedRegex = Regex("^Stored: ([\\d,]+)/")
    private val changeRegex = Regex("([+-])([\\d,]+) ((?:\\w+ )?Kuudra Key)\\b")

    private val inventory = IntArray(Key.entries.size)
    private var ticks = 0

    init {
        on<TickEvent.End> {
            if (ticks++ % 10 != 0) return@on
            val player = mc.player ?: return@on
            inventory.fill(0)
            for (slot in 0 until 36) {
                val item = player.inventory.getItem(slot)
                if (!item.isEmpty) keyOf(item.itemId, item.hoverName.string)?.let { inventory[it.ordinal] += item.count }
            }
            val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return@on
            if (!screen.title.string.noControlCodes.contains("Sack")) return@on
            for (slot in screen.menu.slots) {
                if (slot.container === player.inventory || slot.item.isEmpty) continue
                val key = keyOf(slot.item.itemId, slot.item.hoverName.string) ?: continue
                val stored = slot.item.loreString.firstNotNullOfOrNull { storedRegex.find(it.noControlCodes.trim()) } ?: continue
                store(key, stored.groupValues[1].replace(",", "").toIntOrNull() ?: continue)
            }
        }

        on<MessageEvent.Chat> {
            if (message.startsWith("[Sacks]")) {
                for (text in hoverTexts(component)) for (change in changeRegex.findAll(text.noControlCodes)) {
                    val (sign, amount, name) = change.destructured
                    val key = Key.entries.find { it.itemName == name } ?: continue
                    val known = sack[key.name] ?: continue
                    val number = amount.replace(",", "").toIntOrNull() ?: continue
                    store(key, known + if (sign == "+") number else -number)
                }
            }
            if (missingAlert && message == "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!") {
                val key = Key.entries.getOrNull(KuudraUtils.kuudraTier - 1) ?: return@on
                if (total(key) == 0) alert("§cNo ${key.itemName}!")
            }
        }
    }

    private fun keyOf(id: String, name: String): Key? = Key.entries.find { it.id == id || it.itemName == name.noControlCodes.trim() }

    private fun total(key: Key): Int = inventory[key.ordinal] + (sack[key.name] ?: 0)

    private fun store(key: Key, amount: Int) {
        val new = amount.coerceAtLeast(0)
        if (sack[key.name] == new) return
        sack[key.name] = new
        config?.save()
    }

    /** What the parts of a chat message show when hovered, each text once. */
    private fun hoverTexts(component: Component): Set<String> = component.toFlatList().mapNotNullTo(LinkedHashSet()) {
        (it.style.hoverEvent as? HoverEvent.ShowText)?.value()?.string
    }

    private fun GuiGraphicsExtractor.drawKeys(keys: List<Pair<Key, Int>>): Pair<Int, Int> {
        val lines = listOf("§6Kuudra Keys") + if (keys.isEmpty()) listOf("§cNone") else keys.map { (key, amount) -> "${key.label}§7: §f$amount" }
        lines.forEachIndexed { i, line -> text(line, 0, i * mc.font.lineHeight, Colors.WHITE) }
        return lines.maxOf { getStringWidth(it) } to lines.size * mc.font.lineHeight
    }
}
