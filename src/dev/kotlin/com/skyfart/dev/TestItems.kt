package com.skyfart.dev

import com.skyfart.SkyFart.mc
import com.skyfart.utils.itemId
import com.skyfart.utils.modMessage
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemLore

/**
 * Items with the SkyBlock IDs the features look for (`/sf dev item`, singleplayer only). A right-click on some of them
 * answers as Hypixel would: only for items given here, and only in a singleplayer world.
 */
object TestItems {

    private const val MARK = "skyfart_test"

    enum class TestItem(val id: String, val label: String, val skyBlockId: String, val item: Item, val color: String, vararg val lore: String) {
        RAGNAROCK("ragnarock", "Ragnarock", "RAGNAROCK_AXE", Items.GOLDEN_AXE, "§6", "Strength: +300", "§8Right-click: the cast finishes after 3 seconds."),
        ENDSTONE("endstone", "End Stone", "END_STONE_SWORD", Items.GOLDEN_SWORD, "§5", "§8Right-click: Extreme Focus."),
        LEAP("leap", "Infinileap", "INFINITE_SPIRIT_LEAP", Items.PLAYER_HEAD, "§6", "§8Right-click: the test Leap Menu."),
        HYPERION("hyperion", "Hyperion", "HYPERION", Items.IRON_SWORD, "§6"),
        AOTV("aotv", "AOTV", "ASPECT_OF_THE_VOID", Items.DIAMOND_SHOVEL, "§5", "§8With Ether Transmission."),
        TERMINATOR("terminator", "Terminator", "TERMINATOR", Items.BOW, "§6"),
        ICE_SPRAY("icespray", "Ice Spray", "ICE_SPRAY_WAND", Items.STICK, "§9"),
        PEARLS("pearls", "Pearls", "ENDER_PEARL", Items.ENDER_PEARL, "§f"),

        /** Maxor's crystals are carried in the last hotbar slot, the relics too. */
        CRYSTAL("crystal", "Energy Crystal", "ENERGY_CRYSTAL", Items.END_CRYSTAL, "§b"),
        RELIC("relic", "Green Relic", "GREEN_KING_RELIC", Items.PLAYER_HEAD, "§a", "§8Right-click the green cauldron at 49 7 44.");

        val lastSlot get() = this == CRYSTAL || this == RELIC
    }

    private fun stack(test: TestItem) = ItemStack(test.item, if (test == TestItem.PEARLS) 16 else 1).apply {
        set(DataComponents.CUSTOM_NAME, Component.literal(test.color + test.label).withStyle { it.withItalic(false) })
        set(DataComponents.LORE, ItemLore(test.lore.map { line -> Component.literal(line).withStyle { it.withItalic(false) } }))
        set(DataComponents.CUSTOM_DATA, CustomData.of(CompoundTag().apply {
            putString("id", test.skyBlockId)
            putBoolean(MARK, true)
            if (test == TestItem.AOTV) putInt("ethermerge", 1)
        }))
    }

    private fun isTest(stack: ItemStack) = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getBooleanOr(MARK, false) == true

    /** Gives you [test] and takes it in your hand. */
    fun give(test: TestItem) {
        Simulator.onServer { player ->
            val problem = give(player, test)
            mc.execute { modMessage(problem ?: "You got the test item §f${test.label}§7 (§f${test.skyBlockId}§7).") }
        }
    }

    /** On the server: puts [test] into the hotbar. Returns why it could not. */
    internal fun give(player: ServerPlayer, test: TestItem): String? {
        val inventory = player.inventory
        val slots = if (test.lastSlot) listOf(8) else (0..7).toList()
        val slot = slots.firstOrNull { inventory.getItem(it).let { stack -> isTest(stack) && (test.lastSlot || stack.itemId == test.skyBlockId) } }
            ?: slots.firstOrNull { inventory.getItem(it).isEmpty }
            ?: return if (test.lastSlot) "§7${test.label} goes into your last hotbar slot. Empty it first." else "§7Your hotbar is full."
        inventory.setItem(slot, stack(test))
        if (!test.lastSlot) {
            inventory.selectedSlot = slot
            player.connection.send(ClientboundSetHeldSlotPacket(slot))
        }
        player.inventoryMenu.broadcastChanges()
        return null
    }

    /** Takes the crystal or relic away again, which would start the next run in your hotbar. */
    internal fun clearLastSlot(player: ServerPlayer) {
        if (isTest(player.inventory.getItem(8))) player.inventory.setItem(8, ItemStack.EMPTY)
    }

    private const val CAST_TICKS = 60

    internal fun init() {
        UseItemCallback.EVENT.register { player, level, hand ->
            val stack = player.getItemInHand(hand)
            if (isTest(stack) && mc.hasSingleplayerServer()) {
                val id = stack.itemId
                if (level.isClientSide) {
                    if (id == TestItem.LEAP.skyBlockId) MockMenus.open(MockMenus.Mock.LEAP)
                } else if (player is ServerPlayer) when (id) {
                    TestItem.RAGNAROCK.skyBlockId -> Simulator.later(CAST_TICKS) { if (player.mainHandItem.itemId == id) castRagnarock(player) }
                    TestItem.ENDSTONE.skyBlockId -> Simulator.say(EXTREME_FOCUS)
                }
            }
            InteractionResult.PASS
        }
    }

    internal const val EXTREME_FOCUS = "§dUsed Extreme Focus! (1200 Mana)"

    /** The sound that ends a cast. */
    internal fun castRagnarock(player: ServerPlayer) =
        Simulator.command("execute as ${player.stringUUID} at @s run playsound minecraft:entity.wolf.death master @s ~ ~ ~ 1 1.4920635")
}
