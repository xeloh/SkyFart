package com.skyfart.features.impl.inventory

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.features.impl.inventory.InventoryButtonsPanel.toggle
import com.skyfart.mixin.AbstractRecipeBookScreenAccessor
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.hollowFill
import com.skyfart.utils.render.roundedRectOutlined
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import kotlin.math.abs

/**
 * The Inventory Buttons edit mode (`/sf buttons`): the player's own inventory, with every place for a button on it.
 * Clicking a place opens its editor beside the inventory ([InventoryButtonsPanel]), dragging a button onto another place
 * swaps the two, right-clicking turns one on or off. The items are only shown: no click or key reaches them, so nothing is
 * sent to the server. Only the recipe book button still works, as the places on the left move with the book.
 * Written for SkyFart.
 *
 * Open only because Kotlin takes casts of a final class to the accessors that mixins add for impossible.
 */
open class InventoryButtonsScreen(player: Player) : InventoryScreen(player) {

    /** The place the left button went down on, where, and whether it is being dragged since. */
    private var pressed: InventoryButtons.Slot? = null
    private var pressedX = 0.0
    private var pressedY = 0.0
    private var dragging = false

    private val bookAccess get() = this as AbstractRecipeBookScreenAccessor

    override fun init() {
        super.init()
        pressed = null
        InventoryButtonsPanel.ui.settle()
        // On a narrow window the open recipe book hides the whole inventory.
        if (bookAccess.isSkyfartTooNarrow && bookAccess.skyfartRecipeBook.isVisible) bookAccess.skyfartRecipeBook.toggleVisibility()
    }

    // --- drawing

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, a)
        InventoryButtonsPanel.fit(width, height)
        graphics.nextStratum()
        val hovered = if (InventoryButtonsPanel.isOver(mouseX.toDouble(), mouseY.toDouble())) null else placeAt(mouseX.toDouble(), mouseY.toDouble())
        InventoryButtons.forEachPlace(this) { slot, x, y ->
            drawPlace(graphics, slot, x, y, slot === hovered)
            if (slot === InventoryButtonsPanel.selected) placePanel(x, y)
        }
        if (hovered != null && !dragging) tooltipFor(hovered)?.let { graphics.setComponentTooltipForNextFrame(mc.font, it, mouseX, mouseY) }

        graphics.nextStratum()
        InventoryButtonsPanel.ui.render(graphics, width, height, mouseX, mouseY)

        val held = pressed
        if (held != null && dragging) {
            graphics.nextStratum()
            val half = InventoryButtons.SIZE / 2
            InventoryButtons.drawButton(graphics, held, mouseX - half, mouseY - half, Colors.WHITE, true)
        }
    }

    private fun drawPlace(graphics: GuiGraphicsExtractor, slot: InventoryButtons.Slot, x: Int, y: Int, hovered: Boolean) {
        val right = x + InventoryButtons.SIZE
        val bottom = y + InventoryButtons.SIZE
        val selected = slot === InventoryButtonsPanel.selected
        val lit = hovered || selected
        if (slot.isEmpty || (dragging && slot === pressed)) {
            graphics.roundedRectOutlined(x, y, right, bottom, emptyFill.rgba, (if (lit) Colors.WHITE else emptyOutline).rgba, 1f, 3f)
            if (slot.isEmpty) graphics.text(mc.font, "+", x + 6, y + 5, (if (lit) Colors.WHITE else plus).rgba, false)
            return
        }
        InventoryButtons.drawButton(graphics, slot, x, y, if (lit) Colors.WHITE else InventoryButtons.border, hovered)
        if (!slot.isShown) graphics.fill(x + 1, y + 1, right - 1, bottom - 1, offShade.rgba)
        // A button without a background still shows that it is the one being edited.
        if (slot.config.borderless && selected) graphics.hollowFill(x, y, InventoryButtons.SIZE, InventoryButtons.SIZE, 1, Colors.WHITE)
    }

    private fun tooltipFor(slot: InventoryButtons.Slot): List<Component>? {
        val config = slot.config
        if (config.command.isEmpty()) return null
        return listOfNotNull(
            config.label.ifEmpty { null }?.let { "§f$it" },
            "§7/${config.command}",
            if (config.enabled) null else "§8off",
        ).map(Component::literal)
    }

    /** The tooltips of the items would cover the places and the editor. */
    override fun extractTooltip(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) = Unit

    /**
     * Puts the editor beside the inventory, past all places, on the side the selected place at [placeX], [placeY] is on.
     * Where neither side has the room it goes below or above the place, or next to it.
     */
    private fun placePanel(placeX: Int, placeY: Int) {
        val scale = InventoryButtonsPanel.ui.scale
        val panelWidth = (InventoryButtonsPanel.WIDTH * scale).toInt() + 1
        val panelHeight = (InventoryButtonsPanel.HEIGHT * scale).toInt() + 1
        val size = InventoryButtons.SIZE

        var firstX = leftPos
        var lastX = leftPos + imageWidth
        InventoryButtons.forEachPlace(this) { _, x, _ ->
            firstX = minOf(firstX, x)
            lastX = maxOf(lastX, x + size)
        }
        val leftX = firstX - MARGIN - panelWidth
        val rightX = lastX + MARGIN
        val fitsLeft = leftX >= 0
        val fitsRight = rightX + panelWidth <= width
        val preferLeft = placeX + size / 2 < leftPos + imageWidth / 2
        val below = placeY + size + 2
        val above = placeY - 2 - panelHeight
        val centeredX = placeX + size / 2 - panelWidth / 2
        val centeredY = placeY + size / 2 - panelHeight / 2
        val besideX = if (placeX + size + 2 + panelWidth <= width) placeX + size + 2 else placeX - 2 - panelWidth

        val (wantedX, wantedY) = when {
            fitsLeft && (preferLeft || !fitsRight) -> leftX to centeredY
            fitsRight -> rightX to centeredY
            below + panelHeight <= height -> centeredX to below
            above >= 0 -> centeredX to above
            else -> besideX to centeredY
        }
        val panelX = wantedX.coerceIn(0, (width - panelWidth).coerceAtLeast(0))
        // Not under the controls in the top right corner, if there is room below them.
        val lowest = (height - panelHeight - 1).coerceAtLeast(0)
        val underBar = panelX + panelWidth > width - (InventoryButtonsPanel.BAR_WIDTH + 8) * scale
        val highest = if (underBar) minOf(((InventoryButtonsPanel.barHeight + 8) * scale).toInt() + 1, lowest) else 0
        InventoryButtonsPanel.x = (panelX / scale).toInt()
        InventoryButtonsPanel.y = (wantedY.coerceIn(highest, lowest) / scale).toInt()
    }

    private fun placeAt(mouseX: Double, mouseY: Double): InventoryButtons.Slot? {
        InventoryButtons.forEachPlace(this) { slot, x, y -> if (InventoryButtons.isOver(x, y, mouseX, mouseY)) return slot }
        return null
    }

    // --- input: nothing is passed on to the inventory

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        pressed = null
        dragging = false
        val overPanel = InventoryButtonsPanel.isOver(event.x(), event.y())
        // Also when nothing is there, so a text box loses the focus.
        InventoryButtonsPanel.ui.click(event, doubleClick)
        if (overPanel) return true

        val slot = placeAt(event.x(), event.y())
        when (event.button()) {
            InputConstants.MOUSE_BUTTON_LEFT -> if (slot != null) {
                pressed = slot
                pressedX = event.x()
                pressedY = event.y()
            } else if (!clickBookButton(event, doubleClick) && InventoryButtonsPanel.selected != null) InventoryButtonsPanel.select(null)
            InputConstants.MOUSE_BUTTON_RIGHT -> if (slot != null && !slot.isEmpty) slot.toggle()
        }
        return true
    }

    private fun clickBookButton(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (bookAccess.isSkyfartTooNarrow) return false
        val button = children().firstOrNull { it is ImageButton && it.isMouseOver(event.x(), event.y()) } ?: return false
        return button.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (InventoryButtonsPanel.ui.drag(event)) return true
        val slot = pressed
        if (slot != null && !slot.isEmpty && (abs(event.x() - pressedX) > DRAG_DISTANCE || abs(event.y() - pressedY) > DRAG_DISTANCE)) dragging = true
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        InventoryButtonsPanel.ui.release(event)
        val slot = pressed ?: return true
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true
        val wasDragging = dragging
        pressed = null
        dragging = false
        if (wasDragging) {
            val target = if (InventoryButtonsPanel.isOver(event.x(), event.y())) null else placeAt(event.x(), event.y())
            if (target != null && target !== slot) drop(slot, target)
        } else InventoryButtonsPanel.select(if (slot === InventoryButtonsPanel.selected) null else slot)
        return true
    }

    /** Moves [from]'s button to [target], or swaps the two. An open editor stays with the button it was opened for. */
    private fun drop(from: InventoryButtons.Slot, target: InventoryButtons.Slot) {
        InventoryButtons.swap(from, target)
        when (InventoryButtonsPanel.selected) {
            from -> InventoryButtonsPanel.select(target)
            target -> InventoryButtonsPanel.select(from)
            else -> {}
        }
    }

    override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
        InventoryButtonsPanel.ui.scroll(x, y, scrollY)
        return true
    }

    override fun charTyped(event: CharacterEvent): Boolean = InventoryButtonsPanel.ui.char(event)

    /** Escape closes the editor, then the edit mode; the inventory key closes the inventory as usual. */
    override fun keyPressed(event: KeyEvent): Boolean {
        val ui = InventoryButtonsPanel.ui
        when {
            event.isEscape -> if (InventoryButtonsPanel.selected != null) InventoryButtonsPanel.select(null) else exit()
            ui.key(event) || ui.typing -> {}
            mc.options.keyInventory.matches(event) -> onClose()
        }
        return true
    }

    override fun removed() {
        InventoryButtonsPanel.close()
        super.removed()
    }

    companion object {
        private const val MARGIN = 4

        /** How far the mouse moves before a press becomes a drag. */
        private const val DRAG_DISTANCE = 3

        private val emptyFill = Color(26, 26, 26, 0.55f)
        private val emptyOutline = Color(120, 120, 120, 0.5f)
        private val plus = Color(200, 200, 200, 0.7f)
        private val offShade = Color(26, 26, 26, 0.7f)

        /** Opens the player's inventory in edit mode. */
        fun open() {
            val player = mc.player ?: return
            // Creative has its own inventory screen, which replaces this one.
            if (player.hasInfiniteMaterials()) modMessage("§7Inventory Buttons cannot be edited in creative mode.")
            else SkyFart.openScreen(InventoryButtonsScreen(player))
        }

        /** Back to the normal inventory. */
        fun exit() {
            mc.player?.let { SkyFart.openScreen(InventoryScreen(it)) }
        }
    }
}
