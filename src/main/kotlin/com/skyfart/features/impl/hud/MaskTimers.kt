/*
 * Ported from Odin's Invincibility Timer (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.hud

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.alert
import com.skyfart.utils.createSkullStack
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.itemId
import com.skyfart.utils.loreString
import com.skyfart.utils.noControlCodes
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.SkyBlockLocation
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.toFixed
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.EquipmentSlot

/**
 * When the Spirit Mask, Bonzo's Mask and the Phoenix pet can save you again. A timer starts with Hypixel's chat message
 * and counts server ticks. Nothing is announced to anyone.
 */
object MaskTimers : Module(
    name = "Mask Timers",
    category = Category.DUNGEONS,
    description = "Shows when Spirit Mask, Bonzo's Mask and Phoenix Pet are ready again, and how long they still protect you.",
) {
    private val spirit by BooleanSetting("Spirit Mask", true, desc = "Shows the Spirit Mask.")
    private val bonzo by BooleanSetting("Bonzo's Mask", true, desc = "Shows Bonzo's Mask.")
    private val phoenix by BooleanSetting("Phoenix Pet", true, desc = "Shows the Phoenix Pet.")
    private val show by SelectorSetting("Show", Show.ALWAYS, desc = "Always, or only the ones that are protecting you or on cooldown.")
    private val onlyInDungeons by BooleanSetting("Only in Dungeons", false, desc = "Hides the timers outside of dungeons. They keep counting.")
    private val usedAlert by BooleanSetting("Alert When Used", false, desc = "A title and a sound when one of them saves you.")

    private val hud by HUD("Mask Timers HUD", "Ready and cooldown state of your death protection.", toggleable = false, example = {
        drawTimers(Saver.entries)
        ICON + Saver.entries.maxOf { getStringWidth(it.label(example = true)) } to Saver.entries.size * ROW
    }) {
        if (!SkyBlockLocation.inSkyBlock || onlyInDungeons && !DungeonUtils.inDungeons) return@HUD
        drawTimers(Saver.entries.filter { it.shown && (show == Show.ALWAYS || it.cooldown > 0) })
    }

    private val loreCooldown = Regex("^Cooldown: (\\d+)s$")
    private const val ICON = 18
    private const val ROW = 16

    init {
        on<MessageEvent.Chat> {
            val saver = Saver.entries.firstOrNull { it.message.matches(message) } ?: return@on
            // Bonzo's Mask has a shorter cooldown with a higher Catacombs level; its lore has the real one.
            val seconds = if (saver != Saver.BONZO) null else mc.player?.getItemBySlot(EquipmentSlot.HEAD)?.takeIf { "BONZO_MASK" in it.itemId }
                ?.loreString?.firstNotNullOfOrNull { loreCooldown.matchEntire(it.noControlCodes.trim())?.groupValues?.get(1)?.toIntOrNull() }
            saver.use(seconds)
            if (usedAlert) alert("§6${saver.title}")
        }

        // Another lobby counts its own ticks, and cooldowns do not carry over.
        on<LevelEvent.Load> { Saver.entries.forEach { it.reset() } }
    }

    private fun GuiGraphicsExtractor.drawTimers(savers: List<Saver>) = savers.forEachIndexed { index, saver ->
        item(saver.icon, 0, index * ROW)
        text(saver.label(), ICON, index * ROW + 4, saver.color)
    }

    enum class Show(private val label: String) {
        ALWAYS("Always"), USED("Active or Cooldown");
        override fun toString() = label
    }

    enum class Saver(val title: String, internal val message: Regex, private val protection: Int, private val seconds: Int, private val texture: String) {
        SPIRIT("Spirit Mask", Regex("^Second Wind Activated! Your Spirit Mask saved your life!$"), 60, 30, "9bbe721d7ad8ab965f08cbec0b834f779b5197f79da4aea3d13d253ece9dec2"),
        BONZO("Bonzo's Mask", Regex("^Your (?:. )?Bonzo's Mask saved your life!$"), 60, 180, "12716ecbf5b8da00b05f316ec6af61e8bd02805b21eb8e440151468dc656549c"),
        PHOENIX("Phoenix Pet", Regex("^Your Phoenix Pet saved you from certain death!$"), 80, 60, "66b1b59bc890c9c97527787dde20600c8b86f6b9912d51a6bfcdb0e4c2aa3c97");

        internal val icon by lazy { createSkullStack(texture) }

        internal val shown get() = when (this) {
            SPIRIT -> spirit
            BONZO -> bonzo
            PHOENIX -> phoenix
        }

        private var protectedUntil = 0L
        private var readyAt = 0L

        /** Server ticks. */
        val active: Int get() = (protectedUntil - ServerTick.now).coerceAtLeast(0).toInt()
        val cooldown: Int get() = (readyAt - ServerTick.now).coerceAtLeast(0).toInt()

        internal val color: Color get() = when {
            active > 0 -> Colors.MINECRAFT_GOLD
            cooldown > 0 -> Colors.MINECRAFT_RED
            else -> Colors.MINECRAFT_GREEN
        }

        internal fun label(example: Boolean = false): String = when {
            active > 0 -> "Active ${(active / 20f).toFixed(1)}s"
            cooldown > 0 || example -> "${(cooldown / 20f).toFixed(1)}s"
            else -> "Ready"
        }

        internal fun use(cooldownSeconds: Int?) {
            protectedUntil = ServerTick.now + protection
            readyAt = ServerTick.now + (cooldownSeconds ?: seconds) * 20
        }

        internal fun reset() {
            protectedUntil = 0
            readyAt = 0
        }
    }
}
