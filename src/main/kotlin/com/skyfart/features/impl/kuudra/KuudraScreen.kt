package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.ModuleMenuScreen
import com.skyfart.features.Addon
import com.skyfart.features.Category

/** The Kuudra menu (`/sf kuudra`). */
object KuudraScreen : ModuleMenuScreen(
    "Kuudra",
    listOf(
        Tab(
            "Splits & Profit",
            Section("Splits", KuudraSplits),
            Section("Profit", Vesuvius, KuudraTracker, ChestCap, KuudraKeys),
        ),
        Tab(
            "Boss & Waypoints",
            Section("Boss", KuudraInfo, KuudraDirection, KuudraNametags),
            Section("Waypoints", PearlWaypoints, KuudraWaypoints),
        ),
        Tab(
            "Supply & Build",
            Section("Supplies", SupplyHelper, SupplyProgress, NoPre, *Addon.modules(Category.KUUDRA)),
            Section("Build", BuildHelper, FreshTools),
        ),
        Tab("Stun & Alerts", Section("Stun & Alerts", StunTimer, KuudraAlerts)),
        Tab("Perks", Section("Perks", RemovePerks)),
    ),
)
