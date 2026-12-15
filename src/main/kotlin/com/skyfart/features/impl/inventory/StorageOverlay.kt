package com.skyfart.features.impl.inventory

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.GuiTheme
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.roundedRect
import com.skyfart.utils.render.scissored
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.PriceService
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.math.max
import kotlin.math.min

/**
 * Shows every cached Ender Chest page and Backpack in one scrollable grid while `/storage` or one of its pages is
 * open. Pages are cached as they are viewed ([StorageCache]).
 *
 * Clicking a slot of the open page, or of the player inventory, is a real click on that slot. Clicking another page
 * opens it: through the overview menu when that is open, otherwise with `/enderchest <n>` or `/backpack <n>`,
 * exactly what the page's own button would do. Nothing happens without a click.
 *
 * Menu title detection and the overview slot layout follow LayBalt-QOL's storage overlay (credited in
 * THIRD_PARTY_NOTICES.md); the overlay itself is SkyFart's own.
 */
object StorageOverlay : Module(
    name = "Storage Overlay",
    category = Category.INVENTORY,
    description = "Shows all Ender Chest pages and Backpacks in one scrollable grid inside /storage, and sets how dark the background behind containers is.",
) {
    override val legacyNames: List<String> get() = listOf("Container Background")
    override val legacySwitches: Map<String, String> get() = mapOf("Storage Overlay" to "Storage Grid", "Container Background" to "Custom Background")

    private val grid by BooleanSetting("Storage Grid", true, desc = "Shows all pages in one grid inside /storage. Turn off to only use the background below.")
    private val maxColumns: Int by NumberSetting("Columns", 3, 1..6, 1, desc = "Most pages shown side by side.").withDependency { grid }
    private val scrollSpeed: Int by NumberSetting("Scroll Speed", 24, 6..60, 2, desc = "Pixels moved per scroll step.").withDependency { grid }
    private val showValue by BooleanSetting("Show Value", true, desc = "Shows the total value of all cached pages (uses Container Value's prices).").withDependency { grid }

    init {
        registerSetting(SectionSetting("Container Background"))
        ContainerBackground.settings.forEach(::registerSetting)
    }

    private val enderChestTitle = Regex("""^Ender Chest (?:✦ )?\((\d+)/\d+\)$""")
    private val backpackTitle = Regex("""^.*Backpack (?:✦ )?\(Slot #(\d+)\)$""")

    /** Overview: Ender Chest pages in slots 9-17, Backpacks in 27-44. */
    private fun overviewPage(slot: Int): Int? = when (slot) {
        in 9..17 -> slot - 9
        in 27..44 -> slot - 27 + StorageCache.ENDER_CHEST_PAGES
        else -> null
    }

    private fun overviewSlot(page: Int): Int =
        if (page < StorageCache.ENDER_CHEST_PAGES) page + 9 else page - StorageCache.ENDER_CHEST_PAGES + 27

    private val lockedIcons = setOf(Items.STAINED_GLASS_PANE.red(), Items.STAINED_GLASS_PANE.brown(), Items.DYE.gray())

    /** Which storage menu a screen is: [OVERVIEW], a page index, or null. */
    private const val OVERVIEW = -1
    private var kindScreen: ContainerScreen? = null
    private var kind: Int? = null

    private fun kindOf(screen: ContainerScreen): Int? {
        if (screen === kindScreen) return kind
        val title = screen.title.string
        kindScreen = screen
        kind = when {
            title == "Storage" -> OVERVIEW
            else -> enderChestTitle.find(title)?.let { it.groupValues[1].toInt() - 1 }
                ?: backpackTitle.find(title)?.let { it.groupValues[1].toInt() - 1 + StorageCache.ENDER_CHEST_PAGES }
        }?.takeIf { it == OVERVIEW || it in 0 until StorageCache.PAGES }
        return kind
    }

    @JvmStatic
    fun isShown(screen: AbstractContainerScreen<*>): Boolean = enabled && grid && screen is ContainerScreen && kindOf(screen) != null

    // --- caching

    private var tick = 0
    private var openScreen: ContainerScreen? = null
    private var openTicks = 0

    init {
        ClientTickEvents.END_CLIENT_TICK.register {
            val screen = mc.gui.screen() as? ContainerScreen
            val kind = screen?.let(::kindOf)
            if (kind == null) {
                StorageCache.saveIfDirty(force = true)
                return@register
            }
            if (screen !== openScreen) {
                openScreen = screen
                openTicks = 0
            }
            openTicks++
            if (++tick % 5 != 0) return@register
            capture(screen, kind)
            StorageCache.saveIfDirty()
        }
    }

    /** The open page's contents: the menu rows below the navigation row. */
    private fun pageSlots(screen: ContainerScreen): List<Slot> {
        val rows = screen.menu.rowCount
        return if (rows <= 1) emptyList() else screen.menu.slots.subList(9, rows * 9)
    }

    private fun capture(screen: ContainerScreen, kind: Int) {
        if (kind == OVERVIEW) {
            val unlocked = ArrayList<Int>()
            val locked = ArrayList<Int>()
            for (slot in screen.menu.slots) {
                if (slot.index >= screen.menu.rowCount * 9) break
                val page = overviewPage(slot.index) ?: continue
                if (slot.item.isEmpty) continue
                if (slot.item.item in lockedIcons) locked += page else unlocked += page
            }
            StorageCache.setKnown(unlocked, locked)
        } else {
            val slots = pageSlots(screen)
            if (slots.isEmpty()) return
            // The contents arrive just after the menu opens: an all-empty page replaces a cached one only once it stays empty.
            if (openTicks < 20 && slots.all { it.item.isEmpty } && StorageCache.pages[kind]?.any { !it.isEmpty } == true) return
            StorageCache.update(kind, slots.map { it.item })
        }
    }

    // --- layout

    private const val SLOT = 18
    private const val PAD = 4
    private const val HEADER = 12
    private const val GAP = 6
    private const val PAGE_WIDTH = 9 * SLOT + PAD * 2
    private const val TITLE_BAR = 16
    private const val INVENTORY_HEIGHT = HEADER + 3 * SLOT + 4 + SLOT + PAD

    private class PageBox(val page: Int, val x: Int, val y: Int, val rows: Int, val loaded: Boolean) {
        val height get() = HEADER + max(rows, 1) * SLOT + PAD
    }

    private var scroll = 0
    private var maxScroll = 0
    private var boxes: List<PageBox> = emptyList()
    private var viewX0 = 0
    private var viewY0 = 0
    private var viewX1 = 0
    private var viewY1 = 0
    private var inventoryX = 0
    private var inventoryY = 0

    /** Pages drawn in the last frame, for the self-test. */
    var lastDrawnPages = 0
        private set

    private var valueText: String? = null
    private var valueAt = 0L

    private fun layout(screen: ContainerScreen) {
        StorageCache.ensureLoaded()
        val current = kindOf(screen) ?: OVERVIEW
        val pages = StorageCache.shownPages().toMutableList()
        if (current != OVERVIEW && current !in pages) pages += current
        pages.sort()

        val columns = max(1, min(maxColumns, (screen.width - 16 + GAP) / (PAGE_WIDTH + GAP)))
        val width = columns * PAGE_WIDTH + (columns - 1) * GAP
        val x0 = (screen.width - width) / 2

        val list = ArrayList<PageBox>()
        var y = 0
        var rowHeight = 0
        pages.forEachIndexed { i, page ->
            val column = i % columns
            if (column == 0 && i > 0) {
                y += rowHeight + GAP
                rowHeight = 0
            }
            val rows = if (page == current) pageSlots(screen).size / 9 else (StorageCache.pages[page]?.size ?: 0) / 9
            val box = PageBox(page, x0 + column * (PAGE_WIDTH + GAP), y, rows, page == current || page in StorageCache.pages)
            rowHeight = max(rowHeight, box.height)
            list += box
        }
        val contentHeight = if (list.isEmpty()) 0 else y + rowHeight

        val available = screen.height - TITLE_BAR - GAP - INVENTORY_HEIGHT - 16
        val viewHeight = max(SLOT * 2, min(contentHeight, available))
        val top = max(4, (screen.height - (TITLE_BAR + viewHeight + GAP + INVENTORY_HEIGHT)) / 2)
        viewX0 = x0
        viewX1 = x0 + width
        viewY0 = top + TITLE_BAR
        viewY1 = viewY0 + viewHeight
        maxScroll = max(0, contentHeight - viewHeight)
        scroll = scroll.coerceIn(0, maxScroll)
        boxes = list
        inventoryX = (screen.width - PAGE_WIDTH) / 2
        inventoryY = viewY1 + GAP
    }

    // --- drawing

    private val panel = Color(26, 26, 26, 0.95f)
    private val pageColor = Color(36, 36, 36)
    private val slotColor = Color(20, 20, 20)
    private val hoverColor = Color(255, 255, 255, 0.22f)
    private val scrim = Color(0, 0, 0, 0.55f)

    @JvmStatic
    fun renderBackground(graphics: GuiGraphicsExtractor) {
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), scrim.rgba)
    }

    /** Draws the overlay instead of the container. Returns false if it is not shown for [screen]. */
    @JvmStatic
    fun render(screen: AbstractContainerScreen<*>, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int): Boolean {
        if (!isShown(screen)) return false
        screen as ContainerScreen
        layout(screen)
        val current = kindOf(screen) ?: OVERVIEW
        val accessor = screen as AbstractContainerScreenAccessor
        var hoveredSlot: Slot? = null
        var hoveredStack: ItemStack? = null

        // Title bar and page area.
        graphics.roundedRect(viewX0 - PAD, viewY0 - TITLE_BAR, viewX1 + PAD, viewY1 + PAD, panel.rgba, GuiTheme.RADIUS)
        graphics.text("Storage", viewX0, viewY0 - TITLE_BAR + 4, Colors.WHITE)
        storageValue()?.let { graphics.text(it, viewX1 - getStringWidth(it), viewY0 - TITLE_BAR + 4, GuiTheme.disabledText) }

        var drawn = 0
        graphics.scissored(viewX0 - 1, viewY0, viewX1 + 1, viewY1) {
            for (box in boxes) {
                val y = viewY0 + box.y - scroll
                if (y > viewY1 || y + box.height < viewY0) continue
                drawn++
                val active = box.page == current
                graphics.fill(box.x, y, box.x + PAGE_WIDTH, y + box.height, (if (active) GuiTheme.enabledRow else pageColor).rgba)
                if (active) graphics.fill(box.x, y, box.x + GuiTheme.ACCENT_BAR, y + box.height, Colors.WHITE.rgba)
                graphics.text(StorageCache.name(box.page), box.x + PAD + 1, y + 3, if (active) Colors.WHITE else GuiTheme.disabledText)

                if (!box.loaded) {
                    graphics.text("Click to load", box.x + PAD + 1, y + HEADER + 5, Colors.MINECRAFT_DARK_GRAY)
                    continue
                }
                val items: List<ItemStack> = if (active) pageSlots(screen).map { it.item } else StorageCache.pages[box.page].orEmpty()
                for (i in items.indices) {
                    val sx = box.x + PAD + (i % 9) * SLOT
                    val sy = y + HEADER + (i / 9) * SLOT
                    graphics.fill(sx, sy, sx + 16, sy + 16, slotColor.rgba)
                    val stack = items[i]
                    if (!stack.isEmpty) {
                        graphics.item(stack, sx, sy)
                        graphics.itemDecorations(mc.font, stack, sx, sy)
                    }
                    val inView = mouseY in viewY0 until viewY1
                    if (inView && mouseX in sx - 1 until sx + 17 && mouseY in sy - 1 until sy + 17) {
                        graphics.fill(sx, sy, sx + 16, sy + 16, hoverColor.rgba)
                        if (!stack.isEmpty) hoveredStack = stack
                        if (active) hoveredSlot = pageSlots(screen).getOrNull(i)
                    }
                }
            }
        }
        lastDrawnPages = drawn
        if (boxes.isEmpty()) {
            graphics.text("Open an Ender Chest page or Backpack to cache it.", viewX0, viewY0 + 4, GuiTheme.disabledText)
        }
        if (maxScroll > 0) {
            val track = viewY1 - viewY0
            val thumb = max(12, track * track / (track + maxScroll))
            val ty = viewY0 + (track - thumb) * scroll / maxScroll
            graphics.fill(viewX1 + 1, ty, viewX1 + 3, ty + thumb, Color(255, 255, 255, 0.5f).rgba)
        }

        // Player inventory: the real slots of the open menu.
        val inventory = screen.menu.slots.subList(screen.menu.rowCount * 9, screen.menu.slots.size)
        graphics.roundedRect(inventoryX - PAD, inventoryY, inventoryX + PAGE_WIDTH - PAD, inventoryY + INVENTORY_HEIGHT, panel.rgba, GuiTheme.RADIUS)
        graphics.text("Inventory", inventoryX + 1, inventoryY + 3, GuiTheme.disabledText)
        inventory.forEachIndexed { i, slot ->
            val (sx, sy) = inventorySlotPos(i)
            graphics.fill(sx, sy, sx + 16, sy + 16, slotColor.rgba)
            if (!slot.item.isEmpty) {
                graphics.item(slot.item, sx, sy)
                graphics.itemDecorations(mc.font, slot.item, sx, sy)
            }
            if (SlotBinding.isLocked(slot)) SlotBinding.drawLock(graphics, sx, sy)
            if (mouseX in sx - 1 until sx + 17 && mouseY in sy - 1 until sy + 17) {
                graphics.fill(sx, sy, sx + 16, sy + 16, hoverColor.rgba)
                hoveredSlot = slot
                if (!slot.item.isEmpty) hoveredStack = slot.item
            }
        }

        // The screen's own keys (number keys, drop key) act on the hovered real slot.
        accessor.setSkyfartHoveredSlot(hoveredSlot)

        val carried = screen.menu.carried
        if (!carried.isEmpty) {
            graphics.nextStratum()
            graphics.item(carried, mouseX - 8, mouseY - 8)
            graphics.itemDecorations(mc.font, carried, mouseX - 8, mouseY - 8)
        } else {
            hoveredStack?.let { graphics.setTooltipForNextFrame(mc.font, it, mouseX, mouseY) }
        }
        return true
    }

    /** Inventory slot [i] of the menu's player part: 27 main slots, then the hotbar. */
    private fun inventorySlotPos(i: Int): Pair<Int, Int> {
        val x = inventoryX + (i % 9) * SLOT
        val y = if (i < 27) inventoryY + HEADER + (i / 9) * SLOT else inventoryY + HEADER + 3 * SLOT + 4
        return x to y
    }

    private fun storageValue(): String? {
        if (!showValue || !ContainerValue.enabled) return null
        PriceService.request()
        if (!PriceService.hasPrices) return null
        val now = System.currentTimeMillis()
        if (valueText == null || now - valueAt > 1000) {
            valueAt = now
            val total = ContainerValue.valueOf(StorageCache.pages.values.flatten()).total
            valueText = "Value " + PriceService.formatCoins(total)
        }
        return valueText
    }

    // --- input

    @JvmStatic
    fun onScroll(screen: AbstractContainerScreen<*>, mouseX: Double, mouseY: Double, amount: Double): Boolean {
        if (!isShown(screen)) return false
        if (mouseY < viewY0 || mouseY > viewY1) return true
        scroll = (scroll - (amount * scrollSpeed).toInt()).coerceIn(0, maxScroll)
        return true
    }

    @JvmStatic
    fun mouseClicked(screen: AbstractContainerScreen<*>, event: MouseButtonEvent): Boolean {
        if (!isShown(screen)) return false
        screen as ContainerScreen
        val accessor = screen as AbstractContainerScreenAccessor
        val x = event.x()
        val y = event.y()
        val current = kindOf(screen) ?: OVERVIEW

        // A real slot under the cursor: the open page or the player inventory.
        accessor.skyfartHoveredSlot?.let { slot ->
            val button = when (event.button()) {
                InputConstants.MOUSE_BUTTON_LEFT -> 0
                InputConstants.MOUSE_BUTTON_RIGHT -> 1
                InputConstants.MOUSE_BUTTON_MIDDLE -> 2
                else -> return true
            }
            val input = when {
                button == 2 -> ContainerInput.CLONE
                event.hasShiftDown() -> ContainerInput.QUICK_MOVE
                else -> ContainerInput.PICKUP
            }
            accessor.skyfartSlotClicked(slot, slot.index, button, input)
            return true
        }

        // Another page: open it.
        if (y >= viewY0 && y < viewY1) {
            val box = boxes.firstOrNull {
                val top = viewY0 + it.y - scroll
                x >= it.x && x < it.x + PAGE_WIDTH && y >= top && y < top + it.height
            }
            if (box != null && box.page != current) openPage(box.page, current)
        }
        return true
    }

    private fun openPage(page: Int, current: Int) {
        if (current == OVERVIEW) ContainerHooks.clickSlot(overviewSlot(page))
        else mc.player?.connection?.sendCommand(StorageCache.command(page))
    }
}
