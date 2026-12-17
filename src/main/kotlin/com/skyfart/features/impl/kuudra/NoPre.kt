/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.OrderSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.alert
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.Supply
import net.minecraft.world.phys.Vec3

object NoPre : Module(
    name = "Pre-Spot Alert",
    category = Category.KUUDRA,
    description = "Tells you (only you) when your pre spot or second supply has not spawned, and which crate to take when a teammate reports a missing one."
) {
    private val showCratePriority by BooleanSetting("Show Crate Priority", false, desc = "Tells you which crate to take next when one is missing.")
    private val crateOrder by SelectorSetting("Crate Priority", CrateOrder.STANDARD, desc = "Standard: the usual call for every pre spot and missing crate. My Order: the first crate of your own lists that is not missing. Needs Show Crate Priority.")
    private val advanced by BooleanSetting("Advanced Mode", false, desc = "Provides harder crate priority in certain situations.").withDependency { showCratePriority && crateOrder == CrateOrder.STANDARD }
    private val triangleOrder by OrderSetting("Order from Triangle", listOf(Supply.Shop, Supply.xCannon, Supply.Square, Supply.X, Supply.Equals, Supply.Slash), desc = "Your second crate when your pre spot is Triangle, best first. A missing crate is skipped.", label = ::crateName).withDependency { crateOrder == CrateOrder.MY_ORDER }
    private val xOrder by OrderSetting("Order from X", listOf(Supply.xCannon, Supply.Square, Supply.Shop, Supply.Slash, Supply.Triangle, Supply.Equals), desc = "Your second crate when your pre spot is X, best first. A missing crate is skipped.", label = ::crateName).withDependency { crateOrder == CrateOrder.MY_ORDER }
    private val equalsOrder by OrderSetting("Order from Equals", listOf(Supply.Square, Supply.Shop, Supply.xCannon, Supply.Triangle, Supply.Slash, Supply.X), desc = "Your second crate when your pre spot is Equals, best first. A missing crate is skipped.", label = ::crateName).withDependency { crateOrder == CrateOrder.MY_ORDER }
    private val slashOrder by OrderSetting("Order from Slash", listOf(Supply.Square, Supply.xCannon, Supply.Shop, Supply.X, Supply.Equals, Supply.Triangle), desc = "Your second crate when your pre spot is Slash, best first. A missing crate is skipped.", label = ::crateName).withDependency { crateOrder == CrateOrder.MY_ORDER }

    private val partyRegex =
        Regex("^Party > (\\[[^]]*?])? ?(\\w{1,16}): No ?(Triangle|X|Equals|Slash|xCannon|Square|Shop)!$")
    private val preRegex = Regex("^\\[NPC] Elle: Head over to the main platform, I will join you when I get a bite!$")
    private val startRegex = Regex("^\\[NPC] Elle: Not again!$")

    private var preSpot = Supply.None
    var missing = Supply.None

    init {
        on<MessageEvent.Chat> {
            if (!KuudraUtils.inKuudra) return@on

            when {
                preRegex.matches(message) -> {
                    val playerLocation = mc.player?.blockPosition() ?: return@on
                    preSpot = when {
                        Supply.Triangle.pickUpSpot.closerThan(playerLocation, 15.0) -> Supply.Triangle
                        Supply.X.pickUpSpot.closerThan(playerLocation, 30.0) -> Supply.X
                        Supply.Equals.pickUpSpot.closerThan(playerLocation, 15.0) -> Supply.Equals
                        Supply.Slash.pickUpSpot.closerThan(playerLocation, 15.0) -> Supply.Slash
                        else -> Supply.None
                    }
                    modMessage(if (preSpot == Supply.None) "§cDidn't register your pre-spot because you didn't get there in time." else "Pre-spot: ${preSpot.name}")
                }

                startRegex.matches(message) -> {
                    if (preSpot == Supply.None) return@on
                    var second = false
                    var pre = false
                    var msg = ""
                    KuudraUtils.giantZombies.forEach { supply ->
                        val supplyLoc = Vec3(supply.x, 76.0, supply.z)
                        when {
                            preSpot.pickUpSpot.closerToCenterThan(supplyLoc, 18.0) -> pre = true
                            preSpot == Supply.Triangle && Supply.Shop.pickUpSpot.closerToCenterThan(supplyLoc, 18.0) -> second = true
                            preSpot == Supply.X && Supply.xCannon.pickUpSpot.closerToCenterThan(supplyLoc, 16.0) -> second = true
                            preSpot == Supply.Slash && Supply.Square.pickUpSpot.closerToCenterThan(supplyLoc, 20.0) -> second = true
                        }
                    }
                    if (second && pre) return@on
                    if (!pre && preSpot != Supply.None) msg = "No ${preSpot.name}!"
                    else if (!second) {
                        msg = when (preSpot) {
                            Supply.Triangle -> "No Shop!"
                            Supply.X -> "No xCannon!"
                            Supply.Slash -> "No Square!"
                            else -> return@on
                        }
                    }
                    if (msg.isNotEmpty()) {
                        missing = supplyFrom(msg) ?: missing
                        alert("§c$msg")
                        modMessage("§c$msg §7Tell your party!")
                        if (showCratePriority) cratePriority(missing).takeIf { it.isNotEmpty() }?.let { modMessage("Crate Priority: §e$it") }
                    }
                }

                partyRegex.matches(message) -> {
                    val match = partyRegex.find(message)?.groupValues ?: return@on
                    missing = Supply.valueOf(match.lastOrNull() ?: return@on)
                    if (!showCratePriority) return@on
                    val cratePriority = cratePriority(missing).ifEmpty { return@on }
                    alert(cratePriority)
                    modMessage("Crate Priority: $cratePriority")
                }
            }
        }

        on<LevelEvent.Load> {
            preSpot = Supply.None
            missing = Supply.None
        }
    }

    private fun myCrate(missing: Supply, preSpot: Supply): String {
        val order = when (preSpot) {
            Supply.Triangle -> triangleOrder
            Supply.X -> xOrder
            Supply.Equals -> equalsOrder
            Supply.Slash -> slashOrder
            else -> return ""
        }
        val crate = order.firstOrNull { it != missing } ?: return ""
        // Square has no pile of its own: it fills the one whose crate is missing.
        return if (crate == Supply.Square) "Go Square, place on ${crateName(missing)}" else "Go ${crateName(crate)}"
    }

    private fun supplyFrom(message: String): Supply? = Supply.entries.find { message == "No ${it.name}!" }

    private enum class CrateOrder { STANDARD, MY_ORDER }

    private fun crateName(supply: Supply) = if (supply == Supply.xCannon) "X Cannon" else supply.name

    private fun cratePriority(missing: Supply): String = cratePriority(missing, preSpot)

    internal fun cratePriority(missing: Supply, preSpot: Supply): String {
        if (crateOrder == CrateOrder.MY_ORDER) return myCrate(missing, preSpot)
        return when (missing) {
            // Shop Missing
            Supply.Shop -> when (preSpot) {
                Supply.Triangle, Supply.X -> "Go X Cannon"
                Supply.Equals, Supply.Slash -> "Go Square, place on Shop"
                else -> ""
            }

            // Triangle Missing
            Supply.Triangle -> when (preSpot) {
                Supply.Triangle -> if (advanced) "Pull Square and X Cannon. Next: collect Shop" else "Pull Square. Next: collect Shop"
                Supply.X -> "Go X Cannon"
                Supply.Equals -> if (advanced) "Go Shop" else "Go X Cannon"
                Supply.Slash -> "Go Square, place on Triangle"
                else -> ""
            }

            // Equals Missing
            Supply.Equals -> when (preSpot) {
                Supply.Triangle -> if (advanced) "Go Shop" else "Go X Cannon"
                Supply.X -> "Go X Cannon"
                Supply.Equals -> if (advanced) "Pull Square and X Cannon. Next: collect Shop" else "Pull Square. Next: collect Shop"
                Supply.Slash -> "Go Square, place on Equals"
                else -> ""
            }

            // Slash Missing
            Supply.Slash -> when (preSpot) {
                Supply.Triangle -> "Go Square, place on Slash"
                Supply.X -> "Go X Cannon"
                Supply.Equals -> if (advanced) "Go Shop" else "Go X Cannon"
                Supply.Slash -> if (advanced) "Pull Square and X Cannon. Next: collect Shop" else "Pull Square. Next: collect Shop"
                else -> ""
            }

            // Square Missing
            Supply.Square -> when (preSpot) {
                Supply.Triangle, Supply.Equals -> "Go Shop"
                Supply.X, Supply.Slash -> "Go X Cannon"
                else -> ""
            }

            // X Cannon Missing
            Supply.xCannon -> when (preSpot) {
                Supply.Triangle, Supply.Equals -> "Go Shop"
                Supply.Slash, Supply.X -> "Go Square, place on X Cannon"
                else -> ""
            }

            // X Missing
            Supply.X -> when (preSpot) {
                Supply.Triangle -> "Go X Cannon"
                Supply.X -> if (advanced) "Pull Square and X Cannon. Next: collect Shop" else "Pull Square. Next: collect Shop"
                Supply.Equals -> if (advanced) "Go Shop" else "Go X Cannon"
                Supply.Slash -> "Go Square, place on X"
                else -> ""
            }

            else -> ""
        }
    }
}
