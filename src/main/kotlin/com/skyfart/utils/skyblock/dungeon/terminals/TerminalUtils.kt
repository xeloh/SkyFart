/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils.skyblock.dungeon.terminals

import com.skyfart.SkyFart.mc
import com.skyfart.events.*
import com.skyfart.events.core.EventPriority
import com.skyfart.events.core.on
import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.utils.devMessage
import com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler.TerminalHandler
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

object TerminalUtils {

    private val termSolverRegex = Regex("^(.{1,16}) activated a terminal! \\((\\d)/(\\d)\\)$")

    @JvmStatic var currentTerm: TerminalHandler? = null
        private set
    var lastTermOpened: TerminalHandler? = null
        private set

    private const val REOPEN_TIME = 150L
    private var lastTitle = ""
    private var closedAt = 0L

    init {
        on<ScreenEvent.Open> (EventPriority.HIGHEST) {
            val title = screen.title.string
            // The server may answer a click with the same terminal in a new window, with or without closing the old one.
            // The clicks on their way stay valid then.
            val same = (currentTerm ?: lastTermOpened?.takeIf { it.clicks.isNotEmpty() && System.currentTimeMillis() - closedAt < REOPEN_TIME })
                ?.takeIf { title == lastTitle }
            if (same != null) {
                val closed = currentTerm == null
                currentTerm = same
                same.reopened()
                (screen as? AbstractContainerScreen<*>)?.let { same.opened(it.menu) }
                if (closed) TerminalEvent.Open(same).postAndCatch()
                return@on
            }

            close()
            TerminalTypes.openHandler(title)?.let {
                devMessage("§aNew terminal: §6${it.type.name}")
                currentTerm = it
                lastTitle = title
                (screen as? AbstractContainerScreen<*>)?.let { container -> it.opened(container.menu) }
                TerminalEvent.Open(it).postAndCatch()
                lastTermOpened = it
            }
        }

        on<ScreenCloseEvent> { close() }

        on<SetSlotEvent> {
            if (menu !== (mc.gui.screen() as? AbstractContainerScreen<*>)?.menu) return@on
            currentTerm?.updateSlot(this)
        }

        on<TickEvent.End> {
            currentTerm?.expireClicks()
        }

        on<MessageEvent.Chat> {
            termSolverRegex.find(message)?.let { message ->
                if (message.groupValues[1] == mc.player?.name?.string) lastTermOpened?.let {
                    TerminalEvent.Solve(it).postAndCatch()
                }
            }
        }
    }

    private fun close() {
        val terminal = currentTerm ?: return
        devMessage("§cLeft terminal: §6${terminal.type.name}")
        currentTerm = null
        closedAt = System.currentTimeMillis()
        TerminalEvent.Close(terminal).postAndCatch()
    }
}
