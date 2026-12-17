/*
 * Adapted from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.events.GuiEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Color.Companion.darker
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.Colors
import com.skyfart.utils.DenySound
import com.skyfart.utils.PersonalBest
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalUtils
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen

/**
 * Colors the slots to click in the F7 terminals, drawn over the normal chest screen. A
 * terminal with an unknown layout is left alone. It never clicks: every
 * click is the player's own and goes the vanilla way, or, with Prevent Misclick, is dropped before Minecraft handles
 * it, so nothing is sent for it.
 */
object TerminalSolver : Module(
    name = "Terminal Solver",
    category = Category.DUNGEONS,
    description = "Colors the slots to click in the F7 terminals. Can stop wrong clicks; every click is yours."
) {
    private val simulator by ActionSetting("Open Terminal Simulator", desc = "Practice all six terminals anywhere but in a dungeon (/sf terminals), with random boards and your best times. Nothing is sent to the server.") { TerminalSimulator.open() }
    var simulatorPing: Int by NumberSetting("Simulator Ping", 0, 0..500, 50, unit = "ms", desc = "How late the simulator answers your clicks.")
    val simulatorPBs = PersonalBest(this, "Simulator PBs", practice = true)
    private val preventMisclick by BooleanSetting("Prevent Misclick", true, desc = "Ignores clicks on wrong slots, in the wrong order or with the wrong button. Nothing is sent for them.")
    private val melodyMisclick by BooleanSetting("Include Melody", true, desc = "Melody only takes clicks while the note is on the target column. Turn this off if your ping makes you click early.").withDependency { preventMisclick }
    private val denySound by BooleanSetting("Deny Sound", true, desc = "A quiet note when a click is stopped. Only you hear it.").withDependency { preventMisclick }
    private val hideOthers by BooleanSetting("Hide Other Items", true, desc = "Leaves out the items you do not need to click.")
    private val hideTooltips by BooleanSetting("Hide Tooltips", true, desc = "No item tooltips inside terminals.")
    val clickPrediction by BooleanSetting("Click Prediction", true, desc = "Shows the next step right after your click instead of when the server answers.")
    val terminalReloadThreshold by NumberSetting("Resolve Timeout", 600, 300..1200, 10, unit = "ms", desc = "How long to wait before a click that the server ignored can be made again. With a higher ping it waits longer.")
    private val solveMelody by BooleanSetting("Melody", true, desc = "Also colors the Melody terminal.")
    val rubixMode by SelectorSetting("Rubix Mode", RubixMode.FEWEST_CLICKS, desc = "Fewest Clicks mixes in right clicks (negative numbers), Left Clicks Only does not. Left clicks on negative panes work too, they just take the long way round: -1 is 4 left clicks, -2 is 3.")

    private val showColors by DropdownSetting("Color Settings", desc = "Color options for the terminal solver.")
    private val backgroundColor by ColorSetting("Background", Colors.gray26.withAlpha(0.5f), true, desc = "Background behind the terminal's slots.").withDependency { showColors }
    val panesColor by ColorSetting("Panes", Colors.MINECRAFT_GREEN, true, desc = "Color of the panes terminal solver.").withDependency { showColors }

    val rubixText by ColorSetting("Rubix Text", Colors.WHITE, true, desc = "Text color of the Rubix terminal solver.").withDependency { showColors }
    val rubixColor1 by ColorSetting("Rubix 1", Colors.MINECRAFT_GREEN, true, desc = "Color of the rubix terminal solver for 1 click.").withDependency { showColors }
    val rubixColor2 by ColorSetting("Rubix 2", Colors.MINECRAFT_GREEN.darker(0.5f), true, desc = "Color of the rubix terminal solver for 2 click.").withDependency { showColors }
    val oppositeRubixColor1 by ColorSetting("Rubix -1", Colors.MINECRAFT_DARK_RED, true, desc = "Color of the rubix terminal solver for -1 click.").withDependency { showColors }
    val oppositeRubixColor2 by ColorSetting("Rubix -2", Colors.MINECRAFT_DARK_RED.darker(0.5f), true, desc = "Color of the rubix terminal solver for -2 click.").withDependency { showColors }

    val numbersText by ColorSetting("Numbers Text", Colors.WHITE, true, desc = "Text color of the Numbers terminal solver.").withDependency { showColors }
    val numbers1Color by ColorSetting("Numbers 1", Colors.MINECRAFT_GREEN, true, desc = "Color of the order terminal solver for 1st item.").withDependency { showColors }
    val numbers2Color by ColorSetting("Numbers 2", Colors.MINECRAFT_GREEN.darker(0.5f), true, desc = "Color of the order terminal solver for 2nd item.").withDependency { showColors }
    val numbers3Color by ColorSetting("Numbers 3", Colors.MINECRAFT_GREEN.darker(0.5f).darker(0.5f), true, desc = "Color of the order terminal solver for 3rd item.").withDependency { showColors }
    val numbers4Color by ColorSetting("Numbers 4", Colors.MINECRAFT_GREEN.darker(0.5f).darker(0.5f).darker(0.5f), true, desc = "Color of the order terminal solver for 4th item.").withDependency { showColors }

    val startsWithColor by ColorSetting("Starts With", Colors.MINECRAFT_GREEN, true, desc = "Color of the starts with terminal solver.").withDependency { showColors }

    val selectColor by ColorSetting("Select", Colors.MINECRAFT_GREEN, true, desc = "Color of the select terminal solver.").withDependency { showColors }

    val melodyColumColor by ColorSetting("Melody Column", Colors.MINECRAFT_DARK_PURPLE, true, desc = "Color of the column indicator for melody.").withDependency { showColors && solveMelody }
    val melodyPointerColor by ColorSetting("Melody Pointer", Colors.MINECRAFT_GREEN, true, desc = "Color of the location for pressing for melody.").withDependency { showColors && solveMelody }

    private val showMelody get() = solveMelody || TerminalUtils.currentTerm?.type != TerminalTypes.MELODY

    /** The open terminal, unless it looks different than it should. */
    private val terminal get() = TerminalUtils.currentTerm?.takeIf { !it.unsupported }

    init {
        on<GuiEvent.SlotClick> {
            val terminal = terminal ?: return@on
            if (preventMisclick && (melodyMisclick || terminal.type != TerminalTypes.MELODY) && terminal.isMisclick(slotIndex, mouseButton)) {
                // Cancelled before Minecraft handles the click, so no packet is ever made for it.
                cancel()
                if (denySound) DenySound.play()
                return@on
            }
            terminal.click(slotIndex, mouseButton)
        }

        on<GuiEvent.Render> {
            if (terminal == null || !showMelody || !hideOthers) return@on
            val screen = screen as? AbstractContainerScreen<*> ?: return@on
            guiGraphics.fill(screen.leftPos + 7, screen.topPos + 16, screen.leftPos + screen.imageWidth - 7, screen.topPos + screen.imageHeight - 96, backgroundColor.rgba)
        }

        on<GuiEvent.RenderSlot> {
            if (!showMelody) return@on
            val terminal = terminal ?: return@on
            if (slot.index >= terminal.type.windowSize) return@on

            terminal.getSlotRendering(slot.index)?.let { (color, text) ->
                guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color.rgba)
                text?.let { guiGraphics.centeredText(screen.font, it, slot.x + 8, slot.y + 4, if (terminal.type == TerminalTypes.NUMBERS) numbersText.rgba else rubixText.rgba) }
                cancel() // the item picture, not a click
                return@on
            }
            if (hideOthers) cancel()
        }

        on<GuiEvent.DrawTooltip> {
            if (hideTooltips && terminal != null) cancel()
        }
    }

    enum class RubixMode(private val label: String) {
        FEWEST_CLICKS("Fewest Clicks"), LEFT_CLICKS_ONLY("Left Clicks Only");
        override fun toString() = label
    }
}
