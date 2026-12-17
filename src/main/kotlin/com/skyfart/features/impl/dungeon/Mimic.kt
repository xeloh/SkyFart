/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.events.EntityEvent
import com.skyfart.events.MessageEvent
import com.skyfart.events.core.on
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.Colors
import com.skyfart.clickgui.settings.AlwaysActive
import com.skyfart.utils.alert
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.client.renderer.blockentity.state.ChestRenderState
import net.minecraft.world.entity.monster.zombie.Zombie

@AlwaysActive // the score needs the kills; only the messages depend on the switch
object Mimic : Module(
    name = "Mimic",
    category = Category.DUNGEONS,
    description = "Tells you when the Mimic, a Prince or a Bat dies, and marks trapped chests. Shown only to you."
) {
    private val mimicMessageToggle by BooleanSetting("Mimic Alert", true, desc = "Title, sound and chat line (only you see them) when the Mimic dies.")
    private val princeMessageToggle by BooleanSetting("Prince Alert", true, desc = "Title, sound and chat line (only you see them) when a Prince dies.")
    private val batMessageToggle by BooleanSetting("Bat Alert", false, desc = "Title, sound and chat line (only you see them) when a Bat dies for the bonus score.")

    private val markTrappedChests by BooleanSetting("Mark Trapped Chests", true, desc = "Tints trapped chests red on floors 6 and 7 until the mimic is killed.")

    private val princeRegex = Regex("^A Prince falls\\. \\+1 Bonus Score$")
    private val batRegex = Regex("^A Bat has been slain\\. \\+1 Bonus Score$")

    @JvmStatic
    fun trappedChestTint(state: ChestRenderState, tint: Int): Int =
        if (enabled && markTrappedChests && state.material == ChestRenderState.ChestMaterialType.TRAPPED &&
            !DungeonUtils.mimicKilled && DungeonUtils.inClear && DungeonUtils.isFloor(6, 7)) Colors.MINECRAFT_RED.rgba
        else tint

    private fun announce(text: String) {
        if (!enabled) return
        alert(text)
        modMessage(text)
    }

    init {
        on<EntityEvent.Event> {
            if (DungeonUtils.mimicKilled || !DungeonUtils.isFloor(6, 7) || !DungeonUtils.inClear) return@on
            if (id == 3.toByte() && (entity as? Zombie)?.isBaby == true) {
                if (mimicMessageToggle) announce("§cMimic Killed!")
                DungeonListener.dungeonStats.mimicKilled = true
                DungeonUtils.updateScore()
            }
        }

        on<MessageEvent.Chat> {
            if (DungeonUtils.inClear) when {
                !DungeonUtils.princeKilled && message.matches(princeRegex) -> {
                    if (princeMessageToggle) announce("§ePrince Killed!")
                    DungeonListener.dungeonStats.princeKilled = true
                    DungeonUtils.updateScore()
                }

                message.matches(batRegex) -> {
                    if (batMessageToggle) announce("§aBat Killed!")
                    mc.player?.name?.string?.let { DungeonListener.dungeonStats.batKillers.add(it) }
                    DungeonListener.dungeonStats.batKilled = true
                    DungeonUtils.updateScore()
                }
            }
        }
    }
}
