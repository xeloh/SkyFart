/*
 * Which position means which side is ported from IQAddons (Apache-2.0, see THIRD_PARTY_NOTICES.md).
 * Changed: written in Kotlin for SkyFart, with an arrow and a beam added.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.alert
import com.skyfart.utils.render.drawCustomBeacon
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.entity.monster.cubemob.MagmaCube
import kotlin.math.atan2

object KuudraDirection : Module(
    name = "Direction Alert",
    category = Category.KUUDRA,
    description = "Shows which side Kuudra comes up from in the last phase, with a title, a beam and an arrow."
) {
    private val titleAlert by BooleanSetting("Title Alert", true, desc = "Title and sound with the side Kuudra comes from.")
    private val beam by BooleanSetting("Beam", true, desc = "A beam where Kuudra is.")
    private val arrow by TextHUD("Direction Arrow", "Points to Kuudra from where you look.", example = { "§cRIGHT §f↗" }) {
        val side = side ?: return@TextHUD null
        KuudraUtils.kuudraEntity?.let { "${side.color}${side.name} §f${arrowTo(it)}" }
    }

    private enum class Side(val color: String, val beamColor: Color) {
        RIGHT("§c", Colors.MINECRAFT_RED), FRONT("§2", Colors.MINECRAFT_GREEN), LEFT("§a", Colors.MINECRAFT_GREEN), BACK("§4", Colors.MINECRAFT_DARK_RED)
    }

    private var side: Side? = null

    init {
        on<TickEvent.End> {
            val kuudra = KuudraUtils.kuudraEntity
            if (!KuudraUtils.inKuudra || KuudraUtils.kuudraTier != 5 || KuudraUtils.phase != 4 || kuudra == null || !kuudra.isAlive) {
                side = null
                return@on
            }
            val current = sideOf(kuudra) ?: return@on
            if (current == side) return@on
            side = current
            // Only when he comes up with full health, not while he is being pushed around.
            if (titleAlert && kuudra.health in 24_900f..25_000f) alert("${current.color}§l${current.name}!")
        }

        on<RenderExtractEvent> {
            val side = side ?: return@on
            val kuudra = KuudraUtils.kuudraEntity ?: return@on
            if (beam) drawCustomBeacon("${side.color}${side.name}", BlockPos.containing(kuudra.x, 78.0, kuudra.z), side.beamColor, distance = false)
        }

        on<LevelEvent.Load> { side = null }
    }

    private fun sideOf(kuudra: MagmaCube): Side? = when {
        kuudra.x < -128 -> Side.RIGHT
        kuudra.z > -84 -> Side.FRONT
        kuudra.x > -72 -> Side.LEFT
        kuudra.z < -132 -> Side.BACK
        else -> null
    }

    private val ARROWS = charArrayOf('↑', '↗', '→', '↘', '↓', '↙', '←', '↖')

    private fun arrowTo(kuudra: MagmaCube): Char {
        val player = mc.player ?: return ARROWS[0]
        val yaw = Math.toDegrees(atan2(-(kuudra.x - player.x), kuudra.z - player.z)).toFloat()
        return ARROWS[Math.floorMod(Math.round(Mth.wrapDegrees(yaw - player.yRot) / 45f), 8)]
    }
}
