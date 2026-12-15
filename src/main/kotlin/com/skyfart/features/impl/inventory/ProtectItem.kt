package com.skyfart.features.impl.inventory

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.impl.inventory.ContainerHooks.hovered
import com.skyfart.features.impl.inventory.ContainerHooks.matches
import com.skyfart.features.impl.inventory.ContainerHooks.plainTitle
import com.skyfart.utils.SuccessSound
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.SkyBlockItem
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import java.io.File

/**
 * Protects chosen items from being dropped, sold to NPCs, put into trades or salvaged.
 *
 * Non-stackable items are protected individually by their SkyBlock uuid, stackable ones by their SkyBlock id.
 * Stored in `config/skyfart/protected_items.json`. Toggle with `/sf protectitem` or `/protectitem` (held item) or the Protect Key
 * (hovered item in a menu, held item outside menus).
 *
 * Which menus count as selling and salvaging follows LayBalt-QOL's ProtectItem (credited in
 * THIRD_PARTY_NOTICES.md); the code is SkyFart's own. Hooks: `AbstractContainerScreenMixin.slotClicked` and the
 * drop key in `MinecraftMixin`.
 */
object ProtectItem : Module(
    name = "Protect Item",
    category = Category.INVENTORY,
    description = "Stops protected items from being dropped, sold or salvaged. Toggle with /sf protectitem or the Protect Key.",
    toggled = true,
) {
    private val protectKey = +KeybindSetting("Protect Key", InputConstants.UNKNOWN, "Toggles protection of the hovered item in a menu, or of the held item outside menus.")
        .onPress { toggleHeld() }
    override val legacySettings: Map<String, String> get() = mapOf("Allow to Trade Protected Items" to "Allow Trading", "Protect Recombobulated" to "Protect Recombed")

    private val protectStarred by BooleanSetting("Protect Starred", false, desc = "Also protects every starred (dungeon upgraded) item.")
    private val protectRecombobulated by BooleanSetting("Protect Recombed", false, desc = "Also protects every recombobulated item.")
    private val allowTrade by BooleanSetting("Allow Trading", false, desc = "Lets you put protected items into player trades. Dropping, salvaging and selling to NPCs stay blocked.")
    private val tooltipLine by BooleanSetting("Tooltip Line", true, desc = "Adds \"Protected by SkyFart\" at the bottom of protected items' tooltips.")
    private val protectSound by BooleanSetting("Protect Sound", true, desc = "Plays the Etherwarp sound when an item is protected or unprotected.")

    private val file = File(SkyFart.configDir, "protected_items.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Protected non-stackable items. */
    val uuids: MutableSet<String> = linkedSetOf()

    /** Protected stackable item types. */
    val ids: MutableSet<String> = linkedSetOf()

    private var lastNotice = 0L

    /** Number of clicks or drops blocked since start, read by the self-test. */
    var blockedCount = 0
        private set

    init {
        load()
        ItemTooltipCallback.EVENT.register { stack, _, _, lines ->
            if (tooltipLine && isProtected(stack)) lines.add(TOOLTIP_LINE)
        }
    }

    fun isProtected(stack: ItemStack?): Boolean {
        if (!enabled) return false
        val item = SkyBlockItem.of(stack) ?: return false
        return (if (item.uuid != null) item.uuid in uuids else item.id in ids) ||
            (protectStarred && item.starred) || (protectRecombobulated && item.recombobulated)
    }

    /**
     * Toggles protection of [stack]. Returns the new state, or null if the item cannot be protected. The commands and
     * the Protect Key all end up here, so they behave the same.
     */
    fun toggle(stack: ItemStack?): Boolean? {
        if (!enabled) {
            modMessage("§7Protect Item is off. Turn it on in the ClickGUI under Inventory.")
            return null
        }
        val item = SkyBlockItem.of(stack)
        if (stack == null || item == null) {
            modMessage("§7Only SkyBlock items can be protected.")
            return null
        }
        val set = if (item.uuid != null) uuids else ids
        val key = item.uuid ?: item.id
        val nowProtected = if (key in set) { set.remove(key); false } else { set.add(key); true }
        save()
        val what = if (item.uuid != null) "" else " §8(every ${item.id})"
        modMessage(if (nowProtected) "§fProtected §r${stack.hoverName.string}$what§f." else "§7Removed protection from §r${stack.hoverName.string}$what§7.")
        if (protectSound) SuccessSound.play()
        return nowProtected
    }

    fun toggleHeld() {
        val held = mc.player?.mainHandItem
        if (held == null || held.isEmpty) return modMessage("§7Hold the item you want to protect.")
        toggle(held)
    }

    /** Protect Key in a menu: toggles the hovered item. */
    fun onKey(screen: AbstractContainerScreen<*>, key: InputConstants.Key): Boolean {
        if (!protectKey.matches(key)) return false
        val stack = screen.hovered?.item?.takeUnless { it.isEmpty } ?: return false
        toggle(stack)
        return true
    }

    // --- blocking

    /** Called for the drop key outside of menus. */
    @JvmStatic
    fun blockHeldDrop(): Boolean {
        val held = mc.player?.mainHandItem ?: return false
        if (!isProtected(held)) return false
        notify("dropped", held)
        return true
    }

    /** Returns true if the click would drop, sell, trade or salvage a protected item. */
    fun shouldBlockClick(screen: AbstractContainerScreen<*>, slot: Slot?, slotId: Int, button: Int, input: ContainerInput): Boolean {
        if (!enabled) return false
        val carried = screen.menu.carried

        // Clicking outside the window drops the carried item.
        if (slot == null || slotId == -999) {
            if ((input == ContainerInput.PICKUP || input == ContainerInput.THROW) && isProtected(carried)) return block("dropped", carried)
            return false
        }
        val stack = slot.item
        if (input == ContainerInput.THROW && isProtected(stack)) return block("dropped", stack)

        val kind = menuKind(screen) ?: return false
        if (kind == "traded" && allowTrade) return false
        val fromPlayer = slot.container is Inventory
        when {
            // Moving a protected item from the player's inventory into the menu (NPC shops sell on click).
            fromPlayer && isProtected(stack) -> return block(kind, stack)
            // Placing the carried item into the menu.
            !fromPlayer && input == ContainerInput.PICKUP && isProtected(carried) -> return block(kind, carried)
            // Number keys swap a hotbar item into the menu.
            !fromPlayer && input == ContainerInput.SWAP -> {
                val hotbar = mc.player?.inventory?.getItem(button)
                if (button in 0..8 && isProtected(hotbar)) return block(kind, hotbar!!)
            }
        }
        // Confirming a salvage with a protected item already inside.
        if (kind == "salvaged" && !fromPlayer && stack.hoverName.string.contains("Salvage") &&
            screen.menu.slots.any { it.container !is Inventory && isProtected(it.item) }) {
            return block(kind, screen.menu.slots.first { it.container !is Inventory && isProtected(it.item) }.item)
        }
        return false
    }

    /** "sold", "traded" or "salvaged" for menus that take items away, otherwise null. */
    private fun menuKind(screen: AbstractContainerScreen<*>): String? {
        val title = screen.plainTitle
        if (title.startsWith("You ") && title.length > 4) return "traded"
        if (title.contains("Salvage") || title == "Draconic Sacrifice") return "salvaged"
        for (slot in screen.menu.slots) {
            if (slot.container is Inventory || slot.item.isEmpty) continue
            if (slot.item.hoverName.string == "Sell Item") return "sold"
            val lore = slot.item.get(DataComponents.LORE) ?: continue
            if (lore.lines().any { it.string.contains("Click to buyback") }) return "sold"
        }
        return null
    }

    private fun block(action: String, stack: ItemStack): Boolean {
        notify(action, stack)
        return true
    }

    private fun notify(action: String, stack: ItemStack) {
        blockedCount++
        val now = System.currentTimeMillis()
        if (now - lastNotice < 800) return
        lastNotice = now
        modMessage("§7Stopped §r${stack.hoverName.string}§7 from being $action. §8(protected)")
    }

    /** The line added to protected items' tooltips: `§7Protected by §fSkyFart`. */
    val TOOLTIP_LINE: Component = Component.literal("Protected by ").withStyle(ChatFormatting.GRAY)
        .append(Component.literal("SkyFart").withStyle(ChatFormatting.WHITE))

    // --- storage

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            json.getAsJsonArray("uuids")?.forEach { uuids.add(it.asString) }
            json.getAsJsonArray("ids")?.forEach { ids.add(it.asString) }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            json.add("uuids", JsonArray().apply { uuids.forEach(::add) })
            json.add("ids", JsonArray().apply { ids.forEach(::add) })
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
