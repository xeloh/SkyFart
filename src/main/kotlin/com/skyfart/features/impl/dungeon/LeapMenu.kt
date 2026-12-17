/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

import com.skyfart.utils.render.keepPose
import androidx.compose.runtime.Composable
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.clickgui.ui.hoverable
import com.skyfart.clickgui.ui.rememberHover
import com.skyfart.events.LevelEvent
import com.skyfart.events.SetSlotEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.*
import com.skyfart.utils.Color.Companion.withAlpha
import com.skyfart.utils.render.roundedRect
import com.skyfart.utils.render.text
import com.skyfart.utils.skyblock.dungeon.DungeonClass
import com.skyfart.utils.skyblock.dungeon.DungeonPlayer
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.DungeonUtils.leapTeammates
import com.skyfart.ui.compose.*
import com.skyfart.ui.CustomGUIImpl
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.Items

object LeapMenu : Module(
    name = "Leap Menu",
    category = Category.DUNGEONS,
    description = "Covers the Spirit Leap menu with four large teammate buttons. A button clicks that player's head in the menu, exactly like a normal click.",
    key = null
) {
    val type by SelectorSetting("Sorting", Sorting.ROLE, desc = "Who is in which corner. Class Corners gives each class its usual corner.")
    private val onlyClass by BooleanSetting("Only Classes", false, desc = "Renders classes instead of names.")
    private val backgroundColor by ColorSetting("Background Color", Color(24, 24, 24, 0.92f), true, desc = "Color of the background of the leap menu.")
    private val scale by NumberSetting("Render Scale", 1f, 0.1..2.0, 0.1f, desc = "Scale of the leap menu.", unit = "x")

    private val keybindDropdown by DropdownSetting("Keybinds", desc = "Keybinds for the leap menu.").withDependency { type != Sorting.NONE }
    val keybindType by SelectorSetting("Mode", KeybindMode.CORNERS, desc = "How the keybinds should function.").withDependency { keybindDropdown }

    private val topLeftKeybind by KeybindSetting("Top Left", InputConstants.KEY_1, "Used to click on the first person in the leap menu.").withDependency { keybindType == KeybindMode.CORNERS && keybindDropdown }
    private val topRightKeybind by KeybindSetting("Top Right", InputConstants.KEY_2, "Used to click on the second person in the leap menu.").withDependency { keybindType == KeybindMode.CORNERS && keybindDropdown }
    private val bottomLeftKeybind by KeybindSetting("Bottom Left", InputConstants.KEY_3, "Used to click on the third person in the leap menu.").withDependency { keybindType == KeybindMode.CORNERS && keybindDropdown }
    private val bottomRightKeybind by KeybindSetting("Bottom Right", InputConstants.KEY_4, "Used to click on the fourth person in the leap menu.").withDependency { keybindType == KeybindMode.CORNERS && keybindDropdown }

    private val archerKeybind by KeybindSetting("Archer", InputConstants.KEY_1, "Used to leap to the Archer in the leap menu.").withDependency { keybindType == KeybindMode.CLASS && keybindDropdown }
    private val berserkerKeybind by KeybindSetting("Berserker", InputConstants.KEY_2, "Used to leap to the Berserker in the leap menu.").withDependency { keybindType == KeybindMode.CLASS && keybindDropdown }
    private val healerKeybind by KeybindSetting("Healer", InputConstants.KEY_3, "Used to leap to the Healer in the leap menu.").withDependency { keybindType == KeybindMode.CLASS && keybindDropdown }
    private val mageKeybind by KeybindSetting("Mage", InputConstants.KEY_4, "Used to leap to the Mage in the leap menu.").withDependency { keybindType == KeybindMode.CLASS && keybindDropdown }
    private val tankKeybind by KeybindSetting("Tank", InputConstants.KEY_5, "Used to leap to the Tank in the leap menu.").withDependency { keybindType == KeybindMode.CLASS && keybindDropdown }

    private val onlyLeft by BooleanSetting("Only Left Click", false, desc = "Prevents Leaping With Right Click")
    
    private val EMPTY = DungeonPlayer("Empty", DungeonClass.EMPTY, 0, null)
    private val playerNameRegex = Regex("^(?:\\[.+?] )?(\\w{1,16})$")
    private val leapIndex = HashMap<String, Int>()

    const val BOX_WIDTH = 200
    const val BOX_HEIGHT = 75

    private const val DOUBLE_CLICK_MS = 250L
    private var lastLeap = 0L

    private const val GROW = 5f
    private const val CENTER_GAP = 24
    private const val HOVER_DURATION = 200

    private fun currentLeapScreen(): AbstractContainerScreen<*>? {
        if (!enabled) return null
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return null
        if (!screen.title.string.equalsOneOf("Spirit Leap", "Teleport to Player")) return null
        if (leapTeammates.isEmpty() || leapTeammates.all { it == EMPTY }) return null
        return screen
    }

    init {
        CustomGUIImpl.register(
            enabled = { currentLeapScreen() != null },
            onKey = { event -> leapByKey(event) },
        ) {
            repeat(4) { quadrant -> LeapQuadrant(quadrant) }
        }

        on<SetSlotEvent> {
            currentLeapScreen()?.let {
                if (itemStack.isEmpty || itemStack.item != Items.PLAYER_HEAD) return@on
                val (name) = playerNameRegex.find(itemStack.hoverName.string)?.destructured ?: return@on
                leapIndex[name] = slotIndex
            }
        }

        on<LevelEvent.Load> {
            leapIndex.clear()
        }
    }

    @Composable
    private fun LeapQuadrant(quadrant: Int) {
        val host = LocalHost.current
        val hover = rememberHover(HOVER_DURATION)
        val left = quadrant % 2 == 0
        val top = quadrant < 2

        Canvas { graphics ->
            val player = leapTeammates.getOrNull(quadrant)?.takeIf { it != EMPTY } ?: return@Canvas
            graphics.leapCard(player, if (left) right - CENTER_GAP else x + CENTER_GAP, if (top) bottom - CENTER_GAP else y + CENTER_GAP, left, top, hover.value)
        }
            .width { if (left) host.width / 2 else host.width - host.width / 2 }
            .height { if (top) host.height / 2 else host.height - host.height / 2 }
            .offset({ if (left) 0 else host.width / 2 }, { if (top) 0 else host.height / 2 })
            .tag(quadrant)
            .hoverable(hover)
            .pointerInput {
                val chest = currentLeapScreen() ?: return@pointerInput false
                chest.mouseTrigger(leapTeammates.getOrNull(quadrant) ?: EMPTY, quadrant, it.button())
                true
            }
    }

    private fun GuiGraphicsExtractor.leapCard(player: DungeonPlayer, nearX: Int, nearY: Int, left: Boolean, top: Boolean, hover: Float) {
        val localX = if (left) -BOX_WIDTH else 0
        val localY = if (top) -BOX_HEIGHT else 0
        val grow = hover * GROW

        keepPose {
            pose().translate(nearX.toFloat(), nearY.toFloat())
            pose().scale(scale * (BOX_WIDTH + grow * 2f) / BOX_WIDTH, scale * (BOX_HEIGHT + grow * 2f) / BOX_HEIGHT)

            roundedRect(localX, localY, localX + BOX_WIDTH, localY + BOX_HEIGHT, backgroundColor.rgba, 9f)

            val face = (BOX_HEIGHT * 0.76).toInt()
            (player.playerSkin ?: mc.player?.skin)?.let { PlayerFaceExtractor.extractRenderState(this, it, localX + 9, localY + 9, face) }

            text(
                if (!onlyClass) player.name else player.clazz.name,
                localX + 15 + face,
                localY + (BOX_HEIGHT / 2.5).toInt(),
                player.clazz.color
            )

            if (!onlyClass || player.isDead) {
                text(
                    if (player.isDead) "DEAD" else player.clazz.name.lowercase(),
                    localX + 15 + face,
                    localY + (BOX_HEIGHT / 1.7).toInt(),
                    if (player.isDead) Colors.MINECRAFT_RED else Colors.WHITE
                )
            }

        }
    }

    private fun leapByKey(event: KeyEvent): Boolean {
        if (leapTeammates.isEmpty()) return false
        val keybindList = if (keybindType == KeybindMode.CORNERS) listOf(topLeftKeybind, topRightKeybind, bottomLeftKeybind, bottomRightKeybind)
        else listOf(archerKeybind, berserkerKeybind, healerKeybind, mageKeybind, tankKeybind)
        val pressed = InputConstants.getKey(event)
        if (pressed !in keybindList) return false

        val chest = currentLeapScreen() ?: return false

        val index = if (keybindType == KeybindMode.CORNERS) keybindList.indexOf(pressed)
        else DungeonClass.entries.find { clazz -> clazz.ordinal == keybindList.indexOf(pressed) }
            ?.let { clazz -> leapTeammates.indexOfFirst { it.clazz == clazz } } ?: return false

        if (index < 0) return false

        val playerToLeap = leapTeammates.getOrNull(index) ?: return false
        if (playerToLeap == EMPTY) return false
        if (playerToLeap.isDead) {
            modMessage("This player is dead, can't leap.")
            return true
        }
        leapTo(playerToLeap.name, chest)
        return true
    }

    fun AbstractContainerScreen<*>.mouseTrigger(player: DungeonPlayer, quadrant: Int, button: Int) {
        if (type != Sorting.ROLE && type != Sorting.NONE && leapTeammates.size < quadrant) return

        if (player == EMPTY) return
        if (player.isDead) return modMessage("This player is dead, can't leap.")
        if (onlyLeft && button == InputConstants.MOUSE_BUTTON_RIGHT) return

        leapTo(player.name, this)
    }

    private fun leapTo(name: String, screenHandler: AbstractContainerScreen<*>) {
        if (System.currentTimeMillis() - lastLeap < DOUBLE_CLICK_MS) return
        val index = screenHandler.menu.slots.subList(11, 16).firstOrNull {
            it.item.hoverName.string.substringAfter(' ').equals(name.noControlCodes, true)
        }?.index ?: return
        // The one click the vanilla screen makes for this head: one press of yours, one normal left click.
        mc.gameMode?.handleContainerInput(screenHandler.menu.containerId, index, 0, ContainerInput.PICKUP, mc.player ?: return)
        lastLeap = System.currentTimeMillis()
        modMessage("Teleporting to $name.")
    }

    /**
     * Sorts the list of players based on their default quadrant and class priority.
     * The function first tries to place each player in their default quadrant. If the quadrant is already occupied,
     * the player is added to a second round list. After all players have been processed, the function fills the remaining
     * empty quadrants with the players from the second round list.
     *
     * @param players The list of players to be sorted.
     * @return An array of sorted players.
     */
    fun roleSorting(players: List<DungeonPlayer>): Array<DungeonPlayer> {
        val result = Array(4) { EMPTY }
        val secondRound = mutableListOf<DungeonPlayer>()

        for (player in players.sortedBy { it.clazz.priority }) {
            when {
                result[player.clazz.defaultQuadrant] == EMPTY -> result[player.clazz.defaultQuadrant] = player
                else -> secondRound.add(player)
            }
        }

        if (secondRound.isEmpty()) return result

        result.forEachIndexed { index, _ ->
            when {
                result[index] == EMPTY -> {
                    result[index] = secondRound.removeAt(0)
                    if (secondRound.isEmpty()) return result
                }
            }
        }
        return result
    }

    enum class Sorting(private val label: String) {
        ROLE("Class Corners"),
        CLASS("A-Z Class"),
        NAME("A-Z Name"),
        NONE("No Sorting");

        override fun toString(): String = label
    }
    enum class KeybindMode { CORNERS, CLASS }
}
