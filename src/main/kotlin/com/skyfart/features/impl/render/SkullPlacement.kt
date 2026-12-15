package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.SkyBlockItem
import net.minecraft.core.component.DataComponents
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult

/**
 * Part of [CleanView]: player heads (Power Orbs, talismans, pets, ...) are not placed as blocks. The click on the
 * block is left out, and the game goes on to use the item as if you had clicked the air, so right-click abilities
 * still work. Blocks that do something when clicked (chests, levers, doors, End Portal Frames) still get the click.
 * Hook: `MultiPlayerGameModeMixin`. Written for SkyFart.
 */
object SkullPlacement {
    private val prevent = BooleanSetting("Prevent Placing Skulls", false, desc = "Stops you from placing player heads, such as Power Orbs and other SkyBlock items that are heads. Their right-click abilities still work. Also stops minions, so turn it off to place those.")
    private val protectedOnly = BooleanSetting("Protected Skulls Only", false, desc = "Only stops heads that are protected with Protect Item (/sf protectitem).")
        .withDependency { prevent.value }

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(prevent, protectedOnly)

    private const val NOTICE_MS = 30_000L
    private val noticed = HashMap<String, Long>()

    /** True when using [stack] on the block at [hit] would place a head that should stay in your inventory. */
    @JvmStatic
    fun blocks(player: Player, stack: ItemStack, hit: BlockHitResult): Boolean {
        if (!CleanView.enabled || !prevent.value || !isPlayerSkull(stack)) return false
        if (protectedOnly.value && !ProtectItem.isProtected(stack)) return false
        val state = mc.level?.getBlockState(hit.blockPos) ?: return false
        // Summoning Eyes go into End Portal Frames; that is the server's doing, so it needs the click.
        if (state.`is`(Blocks.END_PORTAL_FRAME)) return false
        if (!player.isSecondaryUseActive && reactsToClicks(state)) return false
        notice(stack)
        return true
    }

    private fun isPlayerSkull(stack: ItemStack): Boolean =
        stack.`is`(Items.PLAYER_HEAD) && (stack.has(DataComponents.PROFILE) || SkyBlockItem.of(stack) != null)

    /** Whether the block's class has click behavior of its own. Fences do too, but only for leads. */
    private fun reactsToClicks(state: BlockState): Boolean = !state.`is`(BlockTags.FENCES) && CLICKABLE.get(state.block.javaClass)

    private val CLICKABLE = object : ClassValue<Boolean>() {
        override fun computeValue(type: Class<*>): Boolean = generateSequence(type) { it.superclass }
            .takeWhile { it != Block::class.java && it != BlockBehaviour::class.java }
            .any { owner -> owner.declaredMethods.any { it.name == "useWithoutItem" || it.name == "useItemOn" } }
    }

    /** Says why nothing was placed, once in a while per item: using an orb on the ground also ends up here. */
    private fun notice(stack: ItemStack) {
        val name = stack.hoverName.string
        val now = System.currentTimeMillis()
        if (now - (noticed[name] ?: 0L) < NOTICE_MS) return
        noticed[name] = now
        modMessage("§7Stopped §r$name§7 from being placed. §8(Clean View: Prevent Placing Skulls)")
    }
}
