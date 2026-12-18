/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.MessageEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.loreString
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.SkyBlockLocation
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * How many arrows are left and which kind is used. Hypixel puts a quiver item into the last hotbar slot while you hold a
 * bow (in a dungeon run, where the map is there, into the first slot of the inventory), and its lore has the number.
 *
 * While the Quiver menu is open, the arrows in it are counted instead, every tick. (The menu's title, the "ARROW" in an
 * arrow's lore and the chat message for a new arrow type are as SkyHanni's QuiverApi knows them; no code is from there.)
 */
object QuiverDisplay : Module(
    name = "Quiver Display",
    category = Category.HUD,
    description = "While you hold a bow: the arrows left in your quiver, and which kind you are shooting.",
) {
    private val showName by BooleanSetting("Show Name", true, desc = "Shows the arrow's name.")
    private val countColor by ColorSetting("Count Color", Colors.MINECRAFT_GREEN, true, desc = "Color of the number of arrows.")
    private val lowAt: Int by NumberSetting("Low Arrows", 200, 0..1000, 10, desc = "The number turns red when there are this many arrows or fewer.")

    private val alwaysShow by BooleanSetting("Always Show", false, desc = "Also shows the last known number while you are not holding a bow.")

    private val hud by HUD("Quiver HUD", "Arrows left in your quiver.", toggleable = false, example = {
        drawQuiver(Quiver(ItemStack(Items.ARROW), "§fFlint Arrow", 1234))
    }) {
        if (shown) quiver?.let { drawQuiver(it) }
    }

    internal val shown: Boolean get() = SkyBlockLocation.inSkyBlock && (alwaysShow || mc.player?.mainHandItem?.item is BowItem)

    class Quiver(val icon: ItemStack, val name: String, val count: Int) {
        internal val key = name.noControlCodes.trim()
    }

    var quiver: Quiver? = null
        private set

    private var lastStack: ItemStack? = null

    private const val HOTBAR_SLOT = 8
    private const val DUNGEON_SLOT = 9
    private val remaining = Regex("^Arrows Remaining: ([\\d,]+)$")

    /** `Active Arrow: Flint Arrow (2,880)`, with or without the number. */
    private val active = Regex("^Active Arrow: (.+?)(?: \\([\\d,]+\\))?$")
    private val arrowRarity = Regex("\\b(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL) ARROW\\b")
    private val selected = Regex("^You set your selected arrow type to (.+)!$")

    /** The name of the arrow you are shooting. */
    private var type: String? = null

    /** What the Quiver menu had when it was last open, by arrow name. */
    private var stored: Map<String, Quiver> = emptyMap()

    init {
        // The slot itself and not slot updates: those are missing when the server sends the whole inventory at once.
        on<TickEvent.End> {
            readSlot()
            (mc.gui.screen() as? ContainerScreen)?.let(::readMenu)
        }

        // Another arrow picked: the quiver item follows once you hold a bow again.
        on<MessageEvent.Chat> {
            type = selected.find(message.noControlCodes.trim())?.groupValues?.get(1) ?: return@on
            stored[type]?.let { quiver = it }
        }
    }

    private fun readSlot() {
        val stack = mc.player?.inventory?.getItem(if (DungeonUtils.inClear) DUNGEON_SLOT else HOTBAR_SLOT) ?: return
        if (stack === lastStack) return
        lastStack = stack
        if (stack.item != Items.FEATHER && stack.item != Items.ARROW) return
        val count = stack.loreString.firstNotNullOfOrNull { remaining.find(it.noControlCodes.trim()) }?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: return
        val read = Quiver(ItemStack(Items.ARROW), stack.hoverName.string, count)
        quiver = read
        type = read.key
        if (stored.isNotEmpty()) stored = stored + (read.key to read)
    }

    /** Counts the arrows in the Quiver menu. The type in use is not marked there, so it stays the one last known. */
    internal fun readMenu(screen: ContainerScreen) {
        if (!SkyBlockLocation.inSkyBlock || screen.title.string.noControlCodes.trim() != "Quiver") return
        val stacks = screen.menu.slots.filter { it.container !== mc.player?.inventory }.map { it.item }.filter { !it.isEmpty }
        // The items arrive after the menu itself.
        if (stacks.isEmpty()) return
        val arrows = LinkedHashMap<String, Quiver>()
        var marked: String? = null
        for (stack in stacks) {
            val lore = stack.loreString.map { it.noControlCodes.trim() }
            lore.firstNotNullOfOrNull { active.find(it) }?.let { marked = it.groupValues[1] }
            if (lore.none(arrowRarity::containsMatchIn)) continue
            val arrow = Quiver(ItemStack(Items.ARROW), stack.hoverName.string, stack.count)
            arrows[arrow.key] = arrows[arrow.key]?.let { Quiver(it.icon, it.name, it.count + arrow.count) } ?: arrow
        }
        stored = arrows
        // Without a known type there is only something to show if the quiver has a single one.
        val used = marked ?: type ?: arrows.keys.singleOrNull() ?: return
        type = used
        quiver = arrows[used] ?: Quiver(ItemStack(Items.ARROW), quiver?.takeIf { it.key == used }?.name ?: "§f$used", 0)
    }

    private fun GuiGraphicsExtractor.drawQuiver(quiver: Quiver): Pair<Int, Int> {
        item(quiver.icon, 0, 0)
        val name = if (showName) "${quiver.name}§8 x" else ""
        val count = "%,d".format(quiver.count)
        val color: Color = if (quiver.count <= lowAt) Colors.MINECRAFT_RED else countColor
        text(name, 18, 4, Colors.WHITE)
        text(count, 18 + getStringWidth(name), 4, color)
        return 18 + getStringWidth(name) + getStringWidth(count) to 16
    }
}
