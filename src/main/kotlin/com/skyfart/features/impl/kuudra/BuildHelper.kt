/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.TickEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors
import com.skyfart.utils.alert
import com.skyfart.utils.render.drawCustomBeacon
import com.skyfart.utils.render.drawText
import com.skyfart.utils.render.getStringWidth
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.phys.Vec3

object BuildHelper : Module(
    name = "Build Helper",
    category = Category.KUUDRA,
    description = "Displays various information about the current state of the ballista build."
) {
    private val buildHelperDraw by BooleanSetting("Render on Ballista", false, desc = "Draws the build information on the ballista.")
    private val unfinishedWaypoints by BooleanSetting("Unfinished Waypoints", true, desc = "Draws waypoints over the unfinished piles.")
    private val hideDefaultTag by BooleanSetting("Hide Default Tag", true, desc = "Hides the default tag for unfinished piles.").withDependency { unfinishedWaypoints }
    private val hud by HUD(name, "Shows information about the build progress.", example = {
        drawBuildInfo()
        getStringWidth("§bFreshers: ${colorBuilders(KuudraUtils.activeFresherCount)}") to mc.font.lineHeight * 3
    }) {
        if (KuudraUtils.inKuudra && KuudraUtils.phase == 2) drawBuildInfo()
    }

    private fun GuiGraphicsExtractor.drawBuildInfo() {
        text("§bFreshers: ${colorBuilders(KuudraUtils.activeFresherCount)}", 0, 0)
        text("§bBuilders: ${colorBuilders(KuudraUtils.playersBuildingAmount)}", 0, 9)
        text("§bBuild: ${colorBuild(KuudraUtils.buildDonePercentage)}%", 0, 18)
    }

    private val stunnerMode by BooleanSetting("Stunner Mode", false, desc = "Shows \"Go to stun\" once the build is far enough. Also on while Remove Perks is set to Stunner.")
    private val stunNotificationNumber by NumberSetting("Stun Percent", 93f, 0..100, desc = "The build % to notify at.", unit = "%").withDependency { stunnerMode || RemovePerks.isStunner }
    private var stunAlerted = false

    init {
        on<LevelEvent.Load> { stunAlerted = false }

        on<TickEvent.End> {
            if (stunAlerted || !KuudraUtils.inKuudra || KuudraUtils.phase != 2 || KuudraUtils.kuudraTier < 3) return@on
            if (!(stunnerMode || (RemovePerks.enabled && RemovePerks.isStunner)) || KuudraUtils.buildDonePercentage < stunNotificationNumber) return@on
            stunAlerted = true
            alert("§l§3Go To Stun!")
        }

        on<RenderExtractEvent> {
            if (!KuudraUtils.inKuudra || KuudraUtils.phase != 2) return@on
            if (buildHelperDraw)
                drawText(
                    "§bBuild §c${colorBuild(KuudraUtils.buildDonePercentage)}%",
                    Vec3(-101.5, 82.0, -105.5),
                    3f,
                    false
                )

            if (buildHelperDraw)
                drawText(
                    "§bBuilders ${colorBuilders(KuudraUtils.playersBuildingAmount)}",
                    Vec3(-101.5, 81.0, -105.5),
                    3f,
                    false
                )

            if (unfinishedWaypoints)
                KuudraUtils.buildingPiles.forEach {
                    drawCustomBeacon(
                        it.name.string,
                        it.blockPosition(),
                        Colors.MINECRAFT_DARK_RED,
                        increase = false,
                        distance = false
                    )
                    if (hideDefaultTag) it.isCustomNameVisible = false
                }
        }
    }

    private fun colorBuild(build: Int): String {
        return when {
            build >= 75 -> "§a$build"
            build >= 50 -> "§e$build"
            build >= 25 -> "§6$build"
            else -> "§c$build"
        }
    }

    private fun colorBuilders(builders: Int): String {
        return when {
            builders >= 3 -> "§a$builders"
            builders >= 2 -> "§e$builders"
            else -> "§c$builders"
        }
    }
}
