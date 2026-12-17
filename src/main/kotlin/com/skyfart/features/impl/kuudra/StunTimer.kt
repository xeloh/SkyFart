/*
 * The pod positions and how to tell you are in Kuudra's stomach are ported from IQAddons (Apache-2.0, see
 * THIRD_PARTY_NOTICES.md). Changed: written in Kotlin for SkyFart; the timer and pod progress are its own.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.ColorSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.RenderExtractEvent
import com.skyfart.events.core.on
import com.skyfart.events.core.onReceive
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color
import com.skyfart.utils.center
import com.skyfart.utils.alert
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.modMessage
import com.skyfart.utils.render.BoxStyle
import com.skyfart.utils.render.drawStyledBox
import com.skyfart.utils.render.drawText
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.toFixed
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object StunTimer : Module(
    name = "Stun Timer & Pods",
    category = Category.KUUDRA,
    description = "Times the stun from the moment the stunner is eaten and shows how far the pod is broken."
) {
    private val stunHud by TextHUD("Stun Timer HUD", "Time since the stunner was eaten.", example = { "§cStun: §f3.20s" }) {
        if (KuudraUtils.inKuudra && eatenTick >= 0) "§cStun: §f${((ServerTick.now - eatenTick) / 20f).toFixed()}s" else null
    }
    private val podHud by TextHUD("Pod Progress HUD", "How far the pod being mined is broken, as the cracks on the block show it.", example = { "§dPod: §f60%" }) {
        if (KuudraUtils.inKuudra && eatenTick >= 0) "§dPod: §f$podProgress%" else null
    }
    private val messages by BooleanSetting("Stun Message", true, desc = "Tells you (only you) how long the stun took.")
    private val stunnedAlert by BooleanSetting("Stunned Alert", true, desc = "Title when the pod is destroyed and Kuudra can be damaged.")
    private val podWaypoints by BooleanSetting("Pod Waypoints", true, desc = "Boxes the pods while you are inside Kuudra.")
    private val podChoice by SelectorSetting("Pod", Pod.ALL, desc = "Which pod to show.").withDependency { podWaypoints }
    private val podColor by ColorSetting("Pod Color", Color(255, 85, 255, 0.5f), true, desc = "Color of the pod boxes.").withDependency { podWaypoints }

    private enum class Pod(private val label: String, val position: Vec3?) {
        ALL("All", null),
        RIGHT("Right", Vec3(-167.5, 28.0, -167.5)),
        LEFT("Left", Vec3(-152.5, 27.0, -172.5)),
        BACK("Back", Vec3(-154.5, 29.0, -156.5));

        override fun toString() = label
    }

    private val eatenRegex = Regex("^(.{1,16}) has been eaten by Kuudra!$")
    private val podRegex = Regex("^(.{1,16}) destroyed one of Kuudra's pods!$")

    private var eatenTick = -1L
    @Volatile private var podProgress = 0

    init {
        on<MessageEvent.Chat> {
            if (!KuudraUtils.inKuudra) return@on
            val eaten = eatenRegex.find(message)?.groupValues?.get(1)
            // Elle is eaten too, at the start of the fight; that is not the stun.
            if (eaten != null && eaten != "Elle") {
                eatenTick = ServerTick.now
                podProgress = 0
            }
            val stunner = podRegex.find(message)?.groupValues?.get(1) ?: return@on
            if (messages && eatenTick >= 0) modMessage("§f$stunner §7stunned Kuudra in §f${((ServerTick.now - eatenTick) / 20f).toFixed()}s")
            if (stunnedAlert) alert("§a§lKuudra Stunned!")
            eatenTick = -1
        }

        onReceive<ClientboundBlockDestructionPacket> {
            if (eatenTick < 0 || progress !in 0..9) return@onReceive
            val center = pos.center
            if (Pod.entries.any { it.position != null && it.position.distanceToSqr(center) < POD_RANGE * POD_RANGE }) podProgress = (progress + 1) * 10
        }

        on<RenderExtractEvent> {
            if (!podWaypoints || !KuudraUtils.inKuudra || !inStomach()) return@on
            for (pod in Pod.entries) {
                val position = pod.position ?: continue
                if (podChoice != Pod.ALL && podChoice != pod) continue
                drawStyledBox(AABB.ofSize(position.add(0.0, 0.5, 0.0), 1.0, 1.0, 1.0), podColor, BoxStyle.FILLED_OUTLINE, false)
                drawText("$pod Pod", position.add(0.0, 1.6, 0.0), 1.2f, false)
            }
        }

        on<LevelEvent.Load> {
            eatenTick = -1
            podProgress = 0
        }
    }

    private const val POD_RANGE = 8.0

    private fun inStomach(): Boolean {
        val player = mc.player ?: return false
        val x = player.x + 161
        val z = player.z + 186
        return player.y < 55 && x * x + z * z <= 40.0 * 40.0
    }
}
