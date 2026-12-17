/*
 * The spots are ported from IQAddons (Apache-2.0, see THIRD_PARTY_NOTICES.md): its preset Kuudra waypoints.
 * Changed: written in Kotlin for SkyFart, with the spots in code instead of an editable file.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.optional
import com.skyfart.utils.Color
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object KuudraWaypoints : Module(
    name = "Skip & DPS Waypoints",
    category = Category.KUUDRA,
    description = "Shows where to stand for the skip and while damaging Kuudra."
) {
    private val skip by BooleanSetting("Skip Spot", true, desc = "Where the stunner stands for the skip, shown from the moment the Ballista is ready.")
    private val skipColor by ColorSetting("Skip Color", Color(0, 255, 255, 0.5f), true, desc = "Color of the skip spot.").withDependency { skip }
    private val mainDps by BooleanSetting("Main DPS Spots", true, desc = "Where to shoot Kuudra from.")
    private val mainColor by ColorSetting("Main DPS Color", Color(255, 255, 255, 0.5f), true, desc = "Color of the main spots.").withDependency { mainDps }
    private val aggroDps by BooleanSetting("Aggro DPS Spots", true, desc = "Where the player with Kuudra's attention stands.")
    private val aggroColor by ColorSetting("Aggro DPS Color", Color(255, 170, 0, 0.5f), true, desc = "Color of the aggro spots.").withDependency { aggroDps }
    private val throughWalls get() = optional("Through Walls")
    private val labels by BooleanSetting("Labels", true, desc = "Writes what each spot is for.")

    private val skipSpots = listOf(Vec3(-174.5, 31.0, -155.5))
    private val mainSpots = listOf(Vec3(-110.5, 78.0, -71.5), Vec3(-110.5, 78.0, -72.5), Vec3(-113.5, 76.0, -68.5), Vec3(-113.5, 76.0, -69.5))
    private val aggroSpots = listOf(Vec3(-88.5, 78.0, -78.5), Vec3(-84.5, 78.0, -85.5), Vec3(-82.5, 78.0, -92.5))

    private const val MAX_DISTANCE = 100.0

    init {
        on<RenderExtractEvent> {
            if (!KuudraUtils.inKuudra || KuudraUtils.phase < 3) return@on
            if (skip && KuudraUtils.phase == 3) spots(skipSpots, "Skip", skipColor)
            if (mainDps) spots(mainSpots, "DPS", mainColor)
            if (aggroDps) spots(aggroSpots, "Aggro", aggroColor)
        }
    }

    private fun RenderExtractEvent.spots(spots: List<Vec3>, label: String, color: Color) {
        val player = mc.player?.position() ?: return
        for (spot in spots) {
            if (spot.distanceToSqr(player) > MAX_DISTANCE * MAX_DISTANCE) continue
            // The block under your feet.
            drawStyledBox(AABB(spot.x - 0.5, spot.y - 1, spot.z - 0.5, spot.x + 0.5, spot.y, spot.z + 0.5), color, BoxStyle.FILLED_OUTLINE, !throughWalls)
            if (labels) drawText(label, spot.add(0.0, 0.5, 0.0), 1.2f, !throughWalls)
        }
    }
}
