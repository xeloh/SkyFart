package com.skyfart.utils.skyblock

import com.skyfart.SkyFart.mc
import com.skyfart.events.LevelEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.TerminalEvent
import com.skyfart.events.core.on
import com.skyfart.features.impl.dungeon.boss.TerminalTimes
import com.skyfart.features.impl.kuudra.KuudraSplits

/**
 * Keeps the best times that are not splits (those are [SplitsManager]'s) whichever modules are on: every terminal type,
 * and your first supply of a Kuudra run. Only reads chat; `/pb` shows the times.
 */
object PersonalBestTracker {
    private const val RUN_START = "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!"
    private val supplyRegex = Regex("^(?:\\[[^]]*] )?(\\w{1,16}) recovered one of Elle's supplies! \\(\\d/\\d\\)$")

    private var kuudraStart = 0L

    init {
        on<TerminalEvent.Solve> {
            TerminalTimes.terminalPBs.time(
                terminal.type.name, (System.currentTimeMillis() - terminal.timeOpened) / 1000f,
                message = "§a${terminal.type.termName} §7solved in §6", sendMessage = TerminalTimes.enabled && TerminalTimes.terminalTimes,
            )
        }

        on<MessageEvent.Chat> {
            if (!KuudraUtils.inKuudra) return@on
            if (message == RUN_START) kuudraStart = System.currentTimeMillis()
            if (kuudraStart == 0L || supplyRegex.find(message)?.groupValues?.get(1) != mc.player?.gameProfile?.name) return@on
            KuudraSplits.personalBests.getOrNull(KuudraUtils.kuudraTier - 1)
                ?.time(KuudraSplits.SUPPLY, (System.currentTimeMillis() - kuudraStart) / 1000f, message = "", sendMessage = false)
        }

        on<LevelEvent.Load> { kuudraStart = 0L }
    }
}
