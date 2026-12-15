package com.skyfart.features.impl.render

import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.Setting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.SkyBlockItem
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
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
 * Nothing is said when a placement is stopped; holding a minion, which is there to be placed, gives a reminder.
 * Hook: `MultiPlayerGameModeMixin`. Written for SkyFart.
 */
object SkullPlacement {
    private val prevent = BooleanSetting("Prevent Placing Skulls", false, desc = "Stops you from placing player heads, such as Power Orbs and other SkyBlock items that are heads. Their right-click abilities still work. Also stops minions, so turn it off to place those.")
    private val protectedOnly = BooleanSetting("Protected Skulls Only", false, desc = "Only stops heads that are protected with Protect Item (/sf protectitem).")
        .withDependency { prevent.value }

    /** Registered on [CleanView], which saves them. */
    val settings: List<Setting<*>> = listOf(prevent, protectedOnly)

    private const val REMINDER_MS = 60_000L
    private val MINION_ID = Regex("[A-Z_]+_GENERATOR_\\d+")
    private var heldMinion: String? = null
    private var reminded = false
    private var lastReminder = 0L

    init {
        ClientTickEvents.END_CLIENT_TICK.register { remindOfMinion() }
    }

    /** True when using [stack] on the block at [hit] would place a head that should stay in your inventory. */
    @JvmStatic
    fun blocks(player: Player, stack: ItemStack, hit: BlockHitResult): Boolean {
        if (!keeps(stack)) return false
        val state = mc.level?.getBlockState(hit.blockPos) ?: return false
        // Summoning Eyes go into End Portal Frames; that is the server's doing, so it needs the click.
        if (state.`is`(Blocks.END_PORTAL_FRAME)) return false
        return player.isSecondaryUseActive || !reactsToClicks(state)
    }

    /** Whether [stack] is a head that the settings keep from being placed. */
    private fun keeps(stack: ItemStack): Boolean =
        CleanView.enabled && prevent.value && isPlayerSkull(stack) && (!protectedOnly.value || ProtectItem.isProtected(stack))

    private fun isPlayerSkull(stack: ItemStack): Boolean =
        stack.`is`(Items.PLAYER_HEAD) && (stack.has(DataComponents.PROFILE) || SkyBlockItem.of(stack) != null)

    /** Whether the block's class has click behavior of its own. Fences do too, but only for leads. */
    private fun reactsToClicks(state: BlockState): Boolean = !state.`is`(BlockTags.FENCES) && CLICKABLE.get(state.block.javaClass)

    private val CLICKABLE = object : ClassValue<Boolean>() {
        override fun computeValue(type: Class<*>): Boolean = generateSequence(type) { it.superclass }
            .takeWhile { it != Block::class.java && it != BlockBehaviour::class.java }
            .any { owner -> owner.declaredMethods.any { it.name == "useWithoutItem" || it.name == "useItemOn" } }
    }

    /** Says why a minion cannot be placed when you take one in hand, at most once a minute. */
    private fun remindOfMinion() {
        val held = mc.player?.mainHandItem
        val minion = held?.takeIf(::keeps)?.let { SkyBlockItem.of(it)?.id }?.takeIf(MINION_ID::matches)
        if (minion == heldMinion) return
        heldMinion = minion
        if (minion == null) return
        val now = System.nanoTime() / 1_000_000
        if (reminded && now - lastReminder < REMINDER_MS) return
        reminded = true
        lastReminder = now
        modMessage("§f[SkyFart] §7Minions are player heads—turn off Prevent Placing Skulls in Clean View to place it.", prefix = "")
    }
}
