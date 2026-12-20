/*
 * Cauldrons and item IDs from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking), item names from LayBalt-QOL (The
 * Unlicense); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.features.impl.dungeon.boss

import com.skyfart.utils.Color
import com.skyfart.utils.Colors
import com.skyfart.utils.itemId
import com.skyfart.utils.noControlCodes
import net.minecraft.core.BlockPos
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3

/** The five relics of the Wither King (M7 phase 5), and the cauldron each belongs in. */
enum class KingRelic(val id: String, val colorCode: Char, val color: Color, val cauldron: BlockPos) {
    Green("GREEN_KING_RELIC", 'a', Colors.MINECRAFT_GREEN, BlockPos(49, 7, 44)),
    Purple("PURPLE_KING_RELIC", '5', Colors.MINECRAFT_DARK_PURPLE, BlockPos(54, 7, 41)),
    Blue("BLUE_KING_RELIC", 'b', Colors.MINECRAFT_BLUE, BlockPos(59, 7, 44)),
    Orange("ORANGE_KING_RELIC", '6', Colors.MINECRAFT_GOLD, BlockPos(57, 7, 42)),
    Red("RED_KING_RELIC", 'c', Colors.MINECRAFT_RED, BlockPos(51, 7, 42));

    val coloredName get() = "§$colorCode$name"

    /** Whether something standing at [pos] is in or above this relic's cauldron. */
    fun isAtCauldron(pos: Vec3): Boolean {
        val x = pos.x - (cauldron.x + 0.5)
        val z = pos.z - (cauldron.z + 0.5)
        return x * x + z * z < 1.5 * 1.5
    }

    companion object {
        /** The hotbar slot a picked up relic goes into. */
        const val SLOT = 8

        fun of(stack: ItemStack): KingRelic? {
            if (stack.isEmpty) return null
            val id = stack.itemId
            return entries.find { it.id == id } ?: named(stack.hoverName.string.noControlCodes)
        }

        fun named(name: String): KingRelic? = entries.find { name.equals("Corrupted ${it.name} Relic", true) }
    }
}
