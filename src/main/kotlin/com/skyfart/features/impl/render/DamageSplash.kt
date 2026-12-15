/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.world.entity.decoration.ArmorStand
import java.util.Optional

/**
 * Damage splashes (the floating numbers when you hit a mob): hide them, or shorten big numbers
 * (`1,250,000` → `1.25M`). Crits (`✧1,234✧`) and normal hits can be set apart.
 *
 * Ported from DulkirMod-Fabric's DamageNumbers (MPL-2.0): the splashes are marker armor stands whose visible name is
 * the number, hidden by hiding the name or shortened by renaming them; crits get the white/yellow/gold/red cycle.
 * Changed: shortening keeps two decimals and works for normal hits too, and a hit's own color is kept.
 */
object DamageSplash : Module(
    name = "Damage Splash",
    category = Category.SKYBLOCK,
    description = "Hides damage numbers or shortens them (1,250,000 → 1.25M).",
) {
    enum class Mode(private val label: String) {
        VANILLA("Vanilla"), SHORTEN("Shorten"), HIDE("Hide");
        override fun toString() = label
    }

    private val crits by SelectorSetting("Crits", Mode.SHORTEN, desc = "Crit splashes (✧1,234✧): vanilla, shortened or hidden.")
    private val normal by SelectorSetting("Normal Hits", Mode.SHORTEN, desc = "Non-crit splashes: vanilla, shortened or hidden.")

    /** A splash: optional crit stars around digits with commas, then up to a few symbols (e.g. a heart). */
    private val SPLASH = Regex("""^(✧)?([\d,]+)(✧)?([^\p{L}\p{N}\s]{0,3})$""")
    private val CRIT_COLORS = listOf(ChatFormatting.WHITE, ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.RED)

    init {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
    }

    private fun tick() {
        if (!enabled || (crits == Mode.VANILLA && normal == Mode.VANILLA)) return
        val level = mc.level ?: return
        for (entity in level.entitiesForRendering()) {
            if (entity !is ArmorStand || !entity.isMarker || !entity.isCustomNameVisible) continue
            val name = entity.customName ?: continue
            val plain = ChatFormatting.stripFormatting(name.string)?.trim() ?: continue
            val match = SPLASH.matchEntire(plain) ?: continue
            val crit = match.groupValues[1].isNotEmpty() || match.groupValues[3].isNotEmpty()
            when (if (crit) crits else normal) {
                Mode.VANILLA -> Unit
                Mode.HIDE -> entity.isCustomNameVisible = false
                Mode.SHORTEN -> {
                    val number = match.groupValues[2].replace(",", "").toLongOrNull() ?: continue
                    if (number < 1000) continue
                    val text = shorten(number)
                    entity.customName = if (crit) critName(text, match.groupValues[4]) else Component.literal(text + match.groupValues[4]).withStyle(firstStyle(name))
                }
            }
        }
    }

    /** `1250000` → `1.25M`; two decimals at most, trailing zeros dropped. */
    fun shorten(value: Long): String {
        val (divisor, suffix) = when {
            value >= 1_000_000_000_000 -> 1e12 to "T"
            value >= 1_000_000_000 -> 1e9 to "B"
            value >= 1_000_000 -> 1e6 to "M"
            value >= 1_000 -> 1e3 to "K"
            else -> return value.toString()
        }
        val scaled = (value / divisor * 100).toLong() / 100.0 // round down, so 999,999 never shows as 1000K
        val text = if (scaled % 1.0 == 0.0) scaled.toLong().toString() else scaled.toString().trimEnd('0').trimEnd('.')
        return text + suffix
    }

    private fun critName(text: String, symbols: String): Component {
        val result: MutableComponent = Component.empty()
        var colorIndex = 0
        for (char in "✧$text✧$symbols") {
            result.append(Component.literal(char.toString()).withStyle(CRIT_COLORS[colorIndex++ % CRIT_COLORS.size]))
        }
        return result
    }

    /** The style of the first piece of text in [component] (the hit's color). */
    private fun firstStyle(component: Component): Style {
        var found: Style = Style.EMPTY
        component.visit({ style, text ->
            if (text.isNotEmpty()) {
                found = style
                Optional.of(Unit)
            } else Optional.empty()
        }, Style.EMPTY)
        return found
    }
}
