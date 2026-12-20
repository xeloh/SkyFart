package com.skyfart.dev

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.features.Module
import com.skyfart.features.impl.dungeon.LeapMenu
import com.skyfart.features.impl.dungeon.boss.TerminalSimulator
import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.features.impl.kuudra.RemovePerks
import com.skyfart.features.impl.kuudra.Vesuvius
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.dungeon.DungeonClass
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonPlayer
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ItemLore

/**
 * Copies of Hypixel menus: the [TerminalSimulator], and for testing in singleplayer (`/sf dev`, not in the public jars). They exist only on the client: a click on one is
 * stopped in `MultiPlayerGameMode.handleContainerInput` (`mixin/MultiPlayerGameModeMockMixin`) and only reported in
 * chat, together with who made it, so nothing is ever sent for them. The terminals react to clicks like the real ones.
 */
object MockMenus {

    /** No real menu has a negative id. */
    const val CONTAINER_ID = -990

    enum class Mock(val id: String, val label: String, val plainTitle: String, val rows: Int, val module: Module) {
        PANES("panes", "Panes", "Correct all the panes!", 5, TerminalSolver),
        NUMBERS("numbers", "Numbers", "Click in order!", 4, TerminalSolver),
        RUBIX("rubix", "Rubix", "Change all to same color!", 5, TerminalSolver),
        STARTS_WITH("startswith", "Starts With", "", 5, TerminalSolver),
        SELECT("select", "Select All", "", 6, TerminalSolver),
        MELODY("melody", "Melody", "Click the button on time!", 6, TerminalSolver),
        PERKS("perks", "Perk Menu", "Perk Menu", 6, RemovePerks),
        LEAP("leap", "Spirit Leap", "Spirit Leap", 4, LeapMenu),
        CHEST("chest", "Paid Chest", "Paid Chest", 6, Vesuvius),

        /** The start menu of the [TerminalSimulator]. */
        SIMULATOR("simulator", "Terminal Simulator", "Terminal Simulator", 3, TerminalSolver);

        val title: String get() = TerminalSimulator.title(this)
    }

    val terminals = listOf(Mock.PANES, Mock.NUMBERS, Mock.RUBIX, Mock.STARTS_WITH, Mock.SELECT, Mock.MELODY)

    /** What clicks on the open mock would have sent: slot and origin (null: your own click). */
    val clicks = ArrayList<Pair<Int, String?>>()

    /** Practice in the simulator: nothing is reported in chat, and a solved terminal leads back to its start menu. */
    private var practice = false
    private var finished = false

    /** A click on its way to the pretended server. */
    private class Late(val tick: Int, val slot: Int, val button: Int)

    private val late = ArrayDeque<Late>()
    private var tick = 0

    /** Opens [mock], or says why not. */
    fun open(mock: Mock, practice: Boolean = mock == Mock.SIMULATOR) {
        val player = mc.player
        if (player == null) return modMessage("§7Join a world first.")
        if (!mc.hasSingleplayerServer()) {
            if (!practice) return modMessage("§7The test menus only work in a singleplayer world.")
            if (DungeonUtils.inDungeons) return modMessage("§7The Terminal Simulator does not open in a dungeon.")
        }
        clicks.clear()
        late.clear()
        finished = false
        this.practice = practice
        TerminalSimulator.roll(random = practice)
        melodyRow = 1
        melodyNote = 1
        melodyStep = 1
        melodyAge = 0
        melodyColumn = (1..5).random()
        if (mock == Mock.LEAP) DungeonListener.leapTeammates = LeapMenu.roleSorting(teammates).toList()
        if (mock != Mock.SIMULATOR && !practice && !mock.module.enabled) modMessage("§e${mock.module.name} is off, so this shows the plain menu. Turn it on in ${if (mock == Mock.PERKS || mock == Mock.CHEST) "/sf kuudra" else "/sf dungeon"}.")
        val menu = menu(CONTAINER_ID, player.inventory, SimpleContainer(mock.rows * 9))
        SkyFart.openScreen(MockScreen(menu, player.inventory, Component.literal(mock.title), mock))
    }

    internal fun menu(id: Int, inventory: Inventory, container: Container): ChestMenu {
        val rows = container.containerSize / 9
        return ChestMenu(menuType(rows), id, inventory, container, rows)
    }

    private fun menuType(rows: Int) = when (rows) {
        3 -> MenuType.GENERIC_9x3
        4 -> MenuType.GENERIC_9x4
        5 -> MenuType.GENERIC_9x5
        else -> MenuType.GENERIC_9x6
    }

    /** Clicks the menus of [terminal] took and ignored, counted on the server. */
    @Volatile internal var taken = 0
    @Volatile internal var ignored = 0

    /** A terminal for the singleplayer server: like Hypixel it answers every click with its contents after that click. */
    internal fun terminal(mock: Mock, id: Int, inventory: Inventory, container: Container): ChestMenu =
        object : ChestMenu(menuType(mock.rows), id, inventory, container, mock.rows) {
            override fun clicked(slotIndex: Int, buttonNum: Int, containerInput: ContainerInput, player: Player) {
                val answer = answer(mock, container::getItem, slotIndex, buttonNum)
                if (answer == null) ignored++ else {
                    container.setItem(slotIndex, answer)
                    taken++
                }
                sendAllDataToRemote()
            }
        }

    /** Puts the items in one by one, as the server does right after opening a menu. */
    @JvmStatic
    fun fill(screen: MockScreen) {
        val items = nextContents ?: contents(screen.mock)
        nextContents = null
        for (slot in 0 until screen.menu.rowCount * 9) screen.menu.setItem(slot, 0, items[slot] ?: filler())
    }

    /** Shows the open start menu again, with its new numbers. */
    internal fun refresh() = (mc.gui.screen() as? MockScreen)?.let(::fill)

    /** Clicks on the mocks are not answered, as if the server was far away. For the self-test. */
    internal var deaf = false

    /** The items for the next mock that opens, instead of its usual ones. */
    private var nextContents: Map<Int, ItemStack>? = null

    /** Shows [mock] again in a new window, as a server can do after a click. */
    internal fun reopen(mock: Mock, items: Map<Int, ItemStack>, rows: Int = mock.rows) {
        val player = mc.player ?: return
        nextContents = items
        practice = false
        finished = false
        late.clear()
        SkyFart.openScreen(MockScreen(menu(CONTAINER_ID, player.inventory, SimpleContainer(rows * 9)), player.inventory, Component.literal(mock.title), mock))
    }

    @JvmStatic
    fun closed(mock: Mock) {
        if (mock == Mock.LEAP) DungeonListener.leapTeammates = emptyList()
    }

    @JvmStatic
    fun clickCount(): Int = clicks.size

    /** A click on the open mock that a real menu would have sent. */
    @JvmStatic
    fun onClick(slot: Int, button: Int, origin: String?) {
        val screen = mc.gui.screen() as? MockScreen ?: return
        clicks += slot to origin
        if (practice) return react(screen, slot, button)
        val item = screen.menu.slots.getOrNull(slot)?.item?.hoverName?.string?.trim().orEmpty()
        modMessage("Would send: §fclick on slot $slot§7${if (item.isEmpty()) "" else " ($item)"} from §f${origin ?: "you"}", PREFIX)
        react(screen, slot, button)
    }

    /** A click on an item that a feature stopped. */
    @JvmStatic
    fun onBlocked(slot: Slot) {
        if (!practice) modMessage("Blocked: the click on §f${slot.item.hoverName.string}§7 sends nothing.", PREFIX)
    }

    private const val PREFIX = "§f[SkyFart Dev] §7"

    // --- contents

    internal val teammates = listOf(
        DungeonPlayer("TestArcher", DungeonClass.ARCHER, 50, null),
        DungeonPlayer("TestBers", DungeonClass.BERSERK, 50, null),
        DungeonPlayer("TestHealer", DungeonClass.HEALER, 50, null),
        DungeonPlayer("TestMage", DungeonClass.MAGE, 50, null),
    )

    internal fun contents(mock: Mock): Map<Int, ItemStack> = when (mock) {
        Mock.PANES, Mock.NUMBERS, Mock.RUBIX, Mock.STARTS_WITH, Mock.SELECT -> TerminalSimulator.board(mock)
        Mock.SIMULATOR -> TerminalSimulator.startMenu()
        Mock.MELODY -> melodyItems()
        Mock.PERKS -> mapOf(
            10 to named(Items.STICK, "Steady Hands"), 11 to named(Items.TNT, "Bomberman"), 12 to named(Items.IRON_PICKAXE, "Mining Frenzy"),
            13 to named(Items.FISHING_ROD, "Elle's Lava Rod"), 14 to named(Items.GOLDEN_PICKAXE, "Elle's Pickaxe"),
            15 to named(Items.TOTEM_OF_UNDYING, "Auto Revive"), 16 to named(Items.GUNPOWDER, "Human Cannonball"),
            19 to named(Items.CHEST, "Fresh Tools I"), 20 to named(Items.ARROW, "Ballista Mechanic I"), 21 to named(Items.BOW, "Multishot I"),
        )
        Mock.CHEST -> mapOf(31 to chest())
        Mock.LEAP -> teammates.withIndex().associate { (index, player) -> LEAP_FIRST + index to named(Items.PLAYER_HEAD, player.name) }
    }

    /** Loot with and without a salvage value, for *Use Salvaged*. */
    private fun chest() = named(Items.CHEST, "Paid Chest").apply {
        fun line(text: String, color: ChatFormatting) = Component.literal(text).withStyle(color)
        set(DataComponents.LORE, ItemLore(listOf(
            line("Contents", ChatFormatting.GRAY),
            line("Crimson Chestplate ", ChatFormatting.GOLD).append(line("✪✪✪", ChatFormatting.GOLD)),
            line("Aurora Staff", ChatFormatting.GOLD),
            line("Molten Cloak", ChatFormatting.GOLD),
            line("Moltenfish Shard", ChatFormatting.GOLD),
            line("Hollow Helmet", ChatFormatting.GOLD),
            line("Crimson Essence", ChatFormatting.LIGHT_PURPLE).append(line(" x2000", ChatFormatting.DARK_GRAY)),
            Component.empty(),
            line("Cost", ChatFormatting.GRAY),
            line("Infernal Kuudra Key", ChatFormatting.GOLD),
            Component.empty(),
            line("Click to open!", ChatFormatting.YELLOW),
        )))
    }

    /** Slot of the first teammate's head. */
    const val LEAP_FIRST = 11

    // --- the Melody terminal: the note moves back and forth in the current row

    /** The column the note has to be in; another one in every row. */
    internal var melodyColumn = 3
    private const val MELODY_ROWS = 3
    private const val MELODY_TICKS = 10

    /** How long the note waits in a new row; as in LayBalt-QOL's simulator. */
    private const val MELODY_NEW_ROW_TICKS = 13
    internal var melodyNote = 1
    private var melodyRow = 1
    private var melodyStep = 1
    private var melodyAge = 0

    /** Stops the note, so the self-test can click at a known moment. */
    internal var melodyFrozen = false

    private fun melodyItems(): Map<Int, ItemStack> = buildMap {
        for (row in listOf(0, MELODY_ROWS + 1)) for (column in 1..5) put(row * 9 + column, if (column == melodyColumn) named(pane(DyeColor.MAGENTA), "Column") else filler())
        for (row in 1..MELODY_ROWS) {
            val active = row == melodyRow
            for (column in 1..5) put(row * 9 + column, named(pane(if (!active) DyeColor.WHITE else if (column == melodyNote) DyeColor.LIME else DyeColor.RED), "Note"))
            put(row * 9 + 7, named(Items.DYED_TERRACOTTA.pick(if (active) DyeColor.LIME else DyeColor.RED), "Row $row"))
        }
    }

    internal fun melodyUpdate(screen: MockScreen) = melodyItems().forEach { (slot, item) -> screen.menu.setItem(slot, 0, item) }

    /** Lets late clicks arrive and moves the Melody note. */
    @JvmStatic
    fun tick(screen: MockScreen) {
        tick++
        while (late.isNotEmpty() && late.first().tick <= tick) late.removeFirst().let { arrive(screen, it.slot, it.button) }
        if (mc.gui.screen() !== screen) return // solved by one of them
        if (screen.mock != Mock.MELODY || melodyFrozen || ++melodyAge < 0 || melodyAge % MELODY_TICKS != 0) return
        if (melodyNote + melodyStep !in 1..5) melodyStep = -melodyStep
        melodyNote += melodyStep
        melodyUpdate(screen)
    }

    internal fun filler() = named(pane(DyeColor.BLACK), " ")

    private fun pane(color: DyeColor): Item = Items.STAINED_GLASS_PANE.pick(color)

    private fun named(item: Item, name: String, count: Int = 1) = ItemStack(item, count).apply { set(DataComponents.CUSTOM_NAME, Component.literal(name)) }

    private fun react(screen: MockScreen, slot: Int, button: Int) {
        if (deaf || finished) return
        if (screen.mock == Mock.SIMULATOR) return TerminalSimulator.pick(slot, button)
        val delay = if (practice) TerminalSolver.simulatorPing / 50 else 0
        if (delay == 0) arrive(screen, slot, button) else late += Late(tick + delay, slot, button)
    }

    private fun arrive(screen: MockScreen, slot: Int, button: Int) {
        if (finished || slot !in 0 until screen.menu.rowCount * 9) return
        if (screen.mock == Mock.MELODY) {
            if (slot % 9 != 7 || slot / 9 != melodyRow) return
            // A click at the wrong time stops the note for a moment.
            if (melodyNote != melodyColumn) melodyAge = -MELODY_TICKS * 2
            else if (practice && melodyRow == MELODY_ROWS) finish(screen)
            else {
                if (practice) TerminalSimulator.clickSound()
                melodyAge = -MELODY_NEW_ROW_TICKS
                melodyRow = melodyRow % MELODY_ROWS + 1
                melodyColumn = (1..5).random()
                melodyUpdate(screen)
            }
            return
        }
        val items = { index: Int -> screen.menu.slots[index].item }
        val answer = answer(screen.mock, items, slot, button)
        if (answer != null) screen.menu.setItem(slot, 0, answer)
        if (!practice) return
        if (answer == null) TerminalSimulator.ignored(screen.mock, items(slot))
        else if (TerminalSimulator.isDone(screen.mock, items)) finish(screen)
        else TerminalSimulator.clickSound()
    }

    private fun finish(screen: MockScreen) {
        finished = true
        TerminalSimulator.clickSound()
        TerminalSimulator.complete(screen.mock, System.currentTimeMillis() - screen.openedAt)
    }

    /** What the server puts into [slot] after a click on it in a terminal (not Melody), or null if it ignores the click. */
    internal fun answer(mock: Mock, items: (Int) -> ItemStack, slot: Int, button: Int): ItemStack? = TerminalSimulator.answer(mock, items, slot, button)
}
