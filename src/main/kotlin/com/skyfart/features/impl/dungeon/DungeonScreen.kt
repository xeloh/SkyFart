package com.skyfart.features.impl.dungeon

import com.skyfart.clickgui.ModuleMenuScreen
import com.skyfart.features.Addon
import com.skyfart.features.Category
import com.skyfart.features.impl.dungeon.boss.*
import com.skyfart.features.impl.dungeon.dungeonwaypoints.DungeonWaypoints
import com.skyfart.features.impl.dungeon.map.DungeonMap
import com.skyfart.features.impl.dungeon.puzzlesolvers.PuzzleSolvers
import com.skyfart.features.impl.hud.MaskTimers

/** The Dungeons menu (`/sf dungeon`). */
object DungeonScreen : ModuleMenuScreen(
    "Dungeons",
    listOf(
        Tab(
            "Map & Score",
            Section("Map & Score", DungeonMap, MapInfo),
            Section("Run", DungeonSplits, MaskTimers, Mimic, RagnarockAlerts),
        ),
        Tab(
            "Rooms & Secrets",
            Section("Puzzles", PuzzleSolvers, PuzzleHud),
            Section("Secrets", SecretHitboxes, SecretClicked, DungeonWaypoints, RoomClear),
            Section("Mobs & Doors", Highlight, DoorHighlight, BloodCamp, MageBeam, *Addon.modules(Category.DUNGEONS)),
        ),
        Tab(
            "F4 / F6 Bosses",
            Section("Floor 4", ThornFight, SpiritBear),
            Section("Floors 5 & 6", LividSolver, TerracottaTimer),
        ),
        Tab(
            "F7 / M7 Solvers",
            Section("Terminals", TerminalSolver, TerminalsStatus, TerminalTimes, TerminalTitles, MelodyProgress, *addons("Terminals")),
            Section("Devices", SimonSays, ArrowAlign, ArrowsDevice, I4Helper, *addons("Devices")),
            Section("Bosses", MaxorCrystals, WithersEsp, TickTimers, IHateDiorite),
        ),
        Tab(
            "Dragons & Leap",
            Section("Dragons", WitherDragons, KingRelics, RelicHelper, *addons("Dragons")),
            Section("Leap", LeapMenu),
        ),
    ),
)

private fun addons(section: String) = Addon.modules(Category.DUNGEONS, section)
