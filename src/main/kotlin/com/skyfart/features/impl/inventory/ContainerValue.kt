package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.roundedRect
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.skyblock.SackContents
import com.skyfart.utils.skyblock.SkyBlockItem
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Totals the Bazaar / lowest BIN value of the items in an open chest, Ender Chest page, backpack or sack and
 * shows it in a panel beside the menu. Prices come from [PriceService], fetched in the background.
 *
 * Price lookup order (Bazaar, then lowest BIN) follows LayBalt-QOL's ItemValues (credited in
 * THIRD_PARTY_NOTICES.md); the panel is SkyFart's own.
 */
object ContainerValue : Module(
    name = "Container Value",
    category = Category.INVENTORY,
    description = "Shows the total Bazaar and lowest BIN value of the items in an open chest, Ender Chest, backpack or sack.",
) {
    private val bazaarPrice by SelectorSetting("Bazaar Price", PriceService.BazaarMode.INSTANT_SELL, desc = "Values Bazaar items at the instant-sell or the instant-buy price.")
    private val topItems: Int by NumberSetting("Top Items", 5, 0..10, 1, desc = "How many of the most valuable items are listed under the total.")
    private val stackSimilar by BooleanSetting("Group Items", true, desc = "Lists items with the same name together.")

    private val sacks by BooleanSetting("Sacks", true, desc = "Also values what is stored in a sack while its menu is open.")

    class Entry(val name: String, var count: Long, var value: Double)

    class Result(val total: Double, val entries: List<Entry>, val priced: Int)

    /** Menus that are storage: chests, Ender Chest pages and backpacks (not shops, the Auction House or other menus). */
    private val storageTitle = Regex("""^(?:(?:Large |Small |Trapped )?Chest|Ender Chest(?: (?:✦ )?\(\d+/\d+\))?|.*Backpack(?: (?:✦ )?\(Slot #\d+\))?)$""")

    fun isStorageMenu(screen: ContainerScreen): Boolean = storageTitle.matches(ChatFormatting.stripFormatting(screen.title.string)?.trim().orEmpty())

    private var cachedFor: ContainerScreen? = null
    private var cachedAt = 0L
    private var cached = Result(0.0, emptyList(), 0)

    /** Last total shown, for the self-test. */
    var lastShownTotal = -1.0
        private set

    /** Total value of [stacks]: Bazaar price first, then lowest BIN; unknown items count as nothing. */
    fun valueOf(stacks: Iterable<ItemStack>): Result {
        val entries = LinkedHashMap<String, Entry>()
        var total = 0.0
        var priced = 0
        for (stack in stacks) {
            val item = SkyBlockItem.of(stack) ?: continue
            val price = PriceService.price(item, bazaarPrice) ?: continue
            val value = price * stack.count
            total += value
            priced++
            val name = ChatFormatting.stripFormatting(stack.hoverName.string) ?: item.id
            val key = if (stackSimilar) name else "$name#$priced"
            val entry = entries.getOrPut(key) { Entry(name, 0L, 0.0) }
            entry.count += stack.count
            entry.value += value
        }
        return Result(total, entries.values.sortedByDescending { it.value }, priced)
    }

    /** Total value of what the sack with these items in its menu holds. */
    fun valueOfSack(stacks: Iterable<ItemStack>): Result {
        val entries = stacks.flatMap(SackContents::of).mapNotNull { stored ->
            PriceService.price(stored.key, bazaarPrice)?.let { Entry(stored.name, stored.count, it * stored.count) }
        }
        return Result(entries.sumOf { it.value }, entries.sortedByDescending { it.value }, entries.size)
    }

    fun draw(screen: ContainerScreen, graphics: GuiGraphicsExtractor) {
        if (!enabled) return
        val sack = sacks && SackContents.isSack(screen)
        if (!sack && !isStorageMenu(screen)) return
        PriceService.request()
        val now = System.currentTimeMillis()
        if (cachedFor !== screen || now - cachedAt > 250) {
            cachedFor = screen
            cachedAt = now
            val items = screen.menu.slots.filter { it.container !is Inventory }.map { it.item }
            cached = if (sack) valueOfSack(items) else valueOf(items)
        }
        val result = cached
        val loading = !PriceService.hasPrices
        if (!loading && result.priced == 0) return

        // The panel goes on the wider side of the menu, past any Inventory Buttons there; item names are shortened to fit.
        val accessor = screen as AbstractContainerScreenAccessor
        val menuLeft = accessor.skyfartLeftPos - InventoryButtons.reserved(screen, InventoryButtons.Side.LEFT)
        val menuRight = accessor.skyfartLeftPos + accessor.skyfartImageWidth + InventoryButtons.reserved(screen, InventoryButtons.Side.RIGHT)
        val spaceLeft = menuLeft - 6
        val spaceRight = screen.width - menuRight - 6
        val space = max(spaceLeft, spaceRight)
        val chrome = PAD * 2 + GuiTheme.ACCENT_BAR

        val values = if (loading) emptyList() else result.entries.take(topItems).map { PriceService.formatCoins(it.value) }
        val valueWidth = values.maxOfOrNull(::getStringWidth) ?: 0
        val nameWidth = min(110, space - chrome - 8 - valueWidth).coerceAtLeast(24)
        val lines = values.mapIndexed { i, value ->
            val entry = result.entries[i]
            trim(if (entry.count > 1) "${"%,d".format(Locale.ROOT, entry.count)}x ${entry.name}" else entry.name, nameWidth) to value
        }
        val title = "Container Value"
        val totalText = if (loading) "Loading prices..." else PriceService.formatCoins(result.total)
        var width = maxOf(getStringWidth(title) + 8 + getStringWidth(totalText), 90)
        for ((name, value) in lines) width = maxOf(width, getStringWidth(name) + 8 + getStringWidth(value))
        width += chrome
        val height = PAD * 2 + 10 + if (lines.isEmpty()) 0 else 4 + lines.size * 10

        val x = if (spaceLeft >= spaceRight) menuLeft - width - 4
        else menuRight + 4
        val y = accessor.skyfartTopPos

        graphics.roundedRect(x, y, x + width, y + height, panel.rgba, 4f)
        graphics.fill(x, y + 3, x + GuiTheme.ACCENT_BAR, y + height - 3, Colors.WHITE.rgba)
        val left = x + PAD + GuiTheme.ACCENT_BAR
        val right = x + width - PAD
        graphics.text(title, left, y + PAD, Colors.WHITE)
        graphics.text(totalText, right - getStringWidth(totalText), y + PAD, if (loading) GuiTheme.disabledText else Colors.WHITE)
        if (lines.isNotEmpty()) {
            val lineY = y + PAD + 11
            graphics.fill(left, lineY, right, lineY + 1, divider.rgba)
            lines.forEachIndexed { i, (name, value) ->
                val rowY = lineY + 4 + i * 10
                graphics.text(name, left, rowY, GuiTheme.disabledText)
                graphics.text(value, right - getStringWidth(value), rowY, Colors.WHITE)
            }
        }
        lastShownTotal = if (loading) -1.0 else result.total
    }

    private const val PAD = 5
    private val panel = Color(26, 26, 26, 0.94f)
    private val divider = Color(62, 62, 62)

    private fun trim(text: String, maxWidth: Int): String {
        if (getStringWidth(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && getStringWidth(text.substring(0, end) + "...") > maxWidth) end--
        return text.substring(0, end) + "..."
    }
}
