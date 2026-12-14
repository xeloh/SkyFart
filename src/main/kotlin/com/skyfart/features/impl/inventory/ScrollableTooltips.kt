package com.skyfart.features.impl.inventory

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.Slot
import org.joml.Matrix3x2fStack

/**
 * Mouse wheel scrolls item tooltips in containers: vertically by default, horizontally with Shift, and zooms with Ctrl.
 *
 * Hooks: `AbstractContainerScreenMixin` feeds the wheel and hovered slot in, `GuiGraphicsExtractorMixin` moves the
 * tooltip. Works with [InventoryScale] because the offset is applied inside the scaled screen.
 */
object ScrollableTooltips : Module(
    name = "Scrollable Tooltips",
    category = Category.INVENTORY,
    description = "Scroll tall item tooltips with the mouse wheel. Shift scrolls sideways, Ctrl zooms.",
) {
    private val scrollSpeed by NumberSetting("Scroll Speed", 12, 1..40, 1, desc = "How far one wheel step moves the tooltip.", unit = "px")
    private val zoom by BooleanSetting("Tooltip Zoom", true, desc = "Ctrl + mouse wheel zooms the tooltip.")
    private val defaultZoom by NumberSetting("Default Zoom", 100, 50..200, 5, desc = "Tooltip size before any zooming.", unit = "%").withDependency { zoom }
    private val resetOnNewItem by BooleanSetting("Reset On New Item", true, desc = "Resets the scroll and zoom when you hover another item.")

    private var offsetX = 0f
    private var offsetY = 0f
    private var zoomSteps = 0
    private var lastSlot: Slot? = null

    private const val ZOOM_STEP = 0.1f

    private val active: Boolean get() = enabled && mc.gui.screen() is AbstractContainerScreen<*>

    private val totalZoom: Float
        get() = if (zoom) (defaultZoom / 100f + zoomSteps * ZOOM_STEP).coerceIn(0.25f, 4f) else 1f

    /** Called whenever a container draws its tooltip, to notice when another slot is hovered. */
    @JvmStatic
    fun onHover(slot: Slot?) {
        if (slot === lastSlot) return
        lastSlot = slot
        if (resetOnNewItem) reset()
    }

    /** Returns true when the wheel was used to move the tooltip and the container should ignore it. */
    @JvmStatic
    fun onScroll(slot: Slot?, scrollX: Double, scrollY: Double): Boolean {
        if (!enabled || slot == null || !slot.hasItem()) return false
        onHover(slot)
        val horizontal = mc.hasShiftDown() || scrollY == 0.0
        val amount = (if (scrollY != 0.0) scrollY else scrollX).toFloat()
        when {
            zoom && mc.hasControlDown() -> zoomSteps += if (amount > 0) 1 else -1
            horizontal -> offsetX += amount * scrollSpeed
            else -> offsetY += amount * scrollSpeed
        }
        return true
    }

    /** Applies the scroll and zoom around the tooltip anchor. Returns false (and leaves [pose] alone) when inactive. */
    @JvmStatic
    fun push(pose: Matrix3x2fStack, anchorX: Int, anchorY: Int): Boolean {
        if (!active) return false
        val scale = totalZoom
        if (offsetX == 0f && offsetY == 0f && scale == 1f) return false
        pose.pushMatrix()
        pose.translate(offsetX, offsetY)
        pose.translate(anchorX.toFloat(), anchorY.toFloat())
        pose.scale(scale, scale)
        pose.translate(-anchorX.toFloat(), -anchorY.toFloat())
        return true
    }

    fun reset() {
        offsetX = 0f
        offsetY = 0f
        zoomSteps = 0
    }
}
