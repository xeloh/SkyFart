package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.skyblock.SkyBlockItem
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.ItemStack
import kotlin.math.roundToInt

/**
 * Shows item ability cooldowns as a durability bar on the item, in the hotbar and in menus.
 *
 * When you right click with an item whose lore has a right-click ability and a `Cooldown: Ns` line, a timer starts
 * for that item (by SkyBlock id, so copies share it). Hypixel's "This ability is on cooldown for Ns." message
 * corrects a running timer, and "You do not have enough mana" cancels one that has just started. The bar fills
 * back up as the cooldown runs out (`ItemMixin`).
 */
object CooldownDisplay : Module(
    name = "Cooldown Display",
    category = Category.HUD,
    description = "Shows item ability cooldowns as a durability bar on the item.",
) {
    private val chatSync by BooleanSetting("Chat Sync", true, desc = "Corrects timers from Hypixel's \"on cooldown\" and \"not enough mana\" messages.")
    private val color by ColorSetting("Color", Color(255, 255, 255), desc = "Color of the cooldown bar.")

    private val COOLDOWN = Regex("""Cooldown: (\d+(?:\.\d+)?)s""")
    private val ON_COOLDOWN = Regex("""^This ability is on cooldown for (\d+(?:\.\d+)?)s\.?$""")
    private const val NO_MANA = "You do not have enough mana"

    private class Timer(val start: Long, val end: Long) {
        val duration get() = (end - start).coerceAtLeast(1L)
    }

    private val timers = HashMap<String, Timer>()
    private var lastStarted: String? = null

    init {
        UseItemCallback.EVENT.register { player, level, hand ->
            if (level.isClientSide) onUse(player.getItemInHand(hand))
            InteractionResult.PASS
        }
        UseBlockCallback.EVENT.register { player, level, hand, _ ->
            if (level.isClientSide) onUse(player.getItemInHand(hand))
            InteractionResult.PASS
        }
        // Not Fabric's GAME event: that one leaves out what Chat Bloat hides, which can be exactly this message.
        on<MessageEvent.Chat> { onChat(message) }
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> timers.clear() }
    }

    private fun key(stack: ItemStack): String? {
        if (stack.isEmpty) return null
        return SkyBlockItem.of(stack)?.id ?: stack.hoverName.string
    }

    /** The cooldown in seconds from the item's lore, if it has a right-click ability. */
    fun cooldownOf(stack: ItemStack): Double? {
        val lore = stack.get(DataComponents.LORE)?.lines() ?: return null
        var rightClick = false
        var seconds: Double? = null
        for (line in lore) {
            val text = ChatFormatting.stripFormatting(line.string) ?: continue
            if (text.contains("RIGHT CLICK")) rightClick = true
            COOLDOWN.find(text)?.let { seconds = it.groupValues[1].toDoubleOrNull() }
        }
        return if (rightClick) seconds?.takeIf { it > 0 } else null
    }

    /** Starts the item's timer when it is used, unless it is already running. */
    fun onUse(stack: ItemStack) {
        if (!enabled) return
        val key = key(stack) ?: return
        val seconds = cooldownOf(stack) ?: return
        val now = System.currentTimeMillis()
        val running = timers[key]
        if (running != null && running.end > now) return
        timers[key] = Timer(now, now + (seconds * 1000).toLong())
        lastStarted = key
    }

    fun onChat(message: String) {
        if (!enabled || !chatSync) return
        val plain = ChatFormatting.stripFormatting(message)?.trim() ?: return
        val now = System.currentTimeMillis()
        if (plain.startsWith(NO_MANA)) {
            val key = lastStarted ?: return
            val timer = timers[key] ?: return
            if (now - timer.start < 1000) timers.remove(key)
            return
        }
        val match = ON_COOLDOWN.find(plain) ?: return
        val left = (match.groupValues[1].toDouble() * 1000).toLong()
        val held = mc.player?.mainHandItem ?: return
        val key = key(held) ?: return
        val full = cooldownOf(held)?.let { (it * 1000).toLong() } ?: left
        timers[key] = Timer(now + left - full.coerceAtLeast(left), now + left)
    }

    /** Remaining fraction (1 = just used, 0 = ready) of [stack]'s cooldown, or null if none is running. */
    fun remaining(stack: ItemStack): Float? {
        if (!enabled || timers.isEmpty()) return null
        val key = key(stack) ?: return null
        val timer = timers[key] ?: return null
        val now = System.currentTimeMillis()
        if (now >= timer.end) {
            timers.remove(key)
            return null
        }
        return ((timer.end - now).toFloat() / timer.duration).coerceIn(0f, 1f)
    }

    // --- ItemMixin hooks; null keeps the vanilla value.

    @JvmStatic
    fun barVisible(stack: ItemStack): Boolean? = if (remaining(stack) != null) true else null

    @JvmStatic
    fun barWidth(stack: ItemStack): Int? = remaining(stack)?.let { (13f * (1f - it)).roundToInt() }

    @JvmStatic
    fun barColor(stack: ItemStack): Int? {
        remaining(stack) ?: return null
        return color.rgba and 0xFFFFFF
    }
}
