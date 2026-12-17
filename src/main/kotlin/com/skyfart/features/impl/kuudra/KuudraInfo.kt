/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors
import com.skyfart.utils.addVec
import com.skyfart.utils.render.drawText
import com.skyfart.utils.render.drawWireFrameBox
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.toFixed

object KuudraInfo : Module(
    name = "Kuudra Hitbox, Hits & HP",
    category = Category.KUUDRA,
    description = "Outlines Kuudra and shows his health and the hits he has taken."
) {
    private val highlightKuudra by BooleanSetting("Highlight Kuudra", true, desc = "Highlights the kuudra entity.")
    private val kuudraColor by ColorSetting("Kuudra Color", Colors.MINECRAFT_RED, true, desc = "Color of the kuudra highlight.").withDependency { highlightKuudra }
    private val kuudraHPDisplay by BooleanSetting("Kuudra HP", true, desc = "Renders Kuudra's HP infront of it.")
    private val healthSize by NumberSetting("Health Size", 4f, 3.0..8.0, 0.1, desc = "Size of the health display.").withDependency { kuudraHPDisplay }
    private val scaledHealth by BooleanSetting("Use Scaled", true, desc = "Use scaled health for the display meaning the health will update in tier 5 when below 25,000.").withDependency { kuudraHPDisplay }
    private val hud by TextHUD("Health Display", "Displays the current health of Kuudra.", example = { "§a99.975M/240M§c❤" }) {
        if (KuudraUtils.inKuudra) KuudraUtils.kuudraEntity?.health?.let(::getCurrentHealthDisplay) else null
    }

    private val hitsHud by TextHUD("Hits Display", "How often Kuudra lost health in this phase, and how much the last hit took.", example = { "§cHits: §f12 §7(-4.2M)" }) {
        if (!KuudraUtils.inKuudra || hits == 0) null
        else "§cHits: §f$hits §7(-${if (KuudraUtils.kuudraTier == 5 && KuudraUtils.phase == 4) "${(lastHit / 1000 * 9.6).toFixed()}M" else "${(lastHit / 1000).toFixed(1)}K"})"
    }

    private var lastHealth = 0f
    private var lastHit = 0f
    private var hits = 0
    private var hitPhase = 0

    init {
        on<TickEvent.End> {
            if (!KuudraUtils.inKuudra) return@on
            val health = KuudraUtils.kuudraEntity?.health ?: return@on
            if (KuudraUtils.phase != hitPhase) {
                hitPhase = KuudraUtils.phase
                hits = 0
            } else if (health < lastHealth) {
                hits++
                lastHit = lastHealth - health
            }
            lastHealth = health
        }

        on<LevelEvent.Load> {
            lastHealth = 0f
            hits = 0
            hitPhase = 0
        }

        on<RenderExtractEvent> {
            if (!KuudraUtils.inKuudra) return@on

            KuudraUtils.kuudraEntity?.let {
                if (highlightKuudra)
                    drawWireFrameBox(it.boundingBox, kuudraColor, depth = true)

                if (kuudraHPDisplay) {
                    drawText(
                        getCurrentHealthDisplay(it.health),
                        it.position().add(it.lookAngle.multiply(13.0, 13.0, 13.0).addVec(y = 10.0)), healthSize, depth = true
                    )
                }
            }
        }
    }

    private fun getCurrentHealthDisplay(kuudraHP: Float): String {
        val color = when {
            kuudraHP > 99000 -> "§a"
            kuudraHP > 75000 -> "§2"
            kuudraHP > 50000 -> "§e"
            kuudraHP > 25000 -> "§6"
            kuudraHP > 10000 -> "§c"
            else -> "§4"
        }
        val health = kuudraHP / 1000

        return when {
            // Scaled
            kuudraHP <= 25000 && scaledHealth && KuudraUtils.kuudraTier == 5 -> "$color${(health * 9.6).toFixed()}M§7/§a240M§c❤"
            // Absolute
            else -> "$color${health}K§7/§a100k§c❤"
        }
    }
}
