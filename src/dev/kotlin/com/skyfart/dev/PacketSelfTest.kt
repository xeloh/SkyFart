package com.skyfart.dev

import com.google.gson.Gson
import com.google.gson.JsonNull
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.ModuleMenuScreen
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.impl.*
import com.skyfart.dev.SelfTest.check
import com.skyfart.dev.SelfTest.log
import com.skyfart.dev.SelfTest.screenshot
import com.skyfart.dev.SelfTest.serverCommand
import com.skyfart.events.ScreenEvent
import com.skyfart.features.Addon
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.inventory.InventoryButtons
import com.skyfart.features.impl.dungeon.DungeonScreen
import com.skyfart.features.impl.dungeon.DungeonSplits
import com.skyfart.features.impl.dungeon.LeapMenu
import com.skyfart.features.impl.dungeon.boss.DragonPriority
import com.skyfart.features.impl.dungeon.boss.MaxorCrystals
import com.skyfart.features.impl.dungeon.boss.TerminalSimulator
import com.skyfart.features.impl.dungeon.boss.TerminalSolver
import com.skyfart.features.impl.dungeon.boss.TerminalTimes
import com.skyfart.features.impl.dungeon.boss.WitherDragons
import com.skyfart.features.impl.dungeon.boss.WitherDragonsEnum
import com.skyfart.features.impl.inventory.ContainerHooks
import com.skyfart.features.impl.kuudra.KuudraScreen
import com.skyfart.features.impl.kuudra.KuudraSplits
import com.skyfart.features.impl.kuudra.NoPre
import com.skyfart.features.impl.kuudra.RemovePerks
import com.skyfart.features.impl.misc.AutoSprint
import com.skyfart.features.impl.render.ItemAnimations
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.utils.ServerStats
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.SkyBlockLocation
import com.skyfart.utils.skyblock.SplitsManager
import com.skyfart.utils.skyblock.Supply
import com.skyfart.utils.skyblock.dungeon.DungeonClass
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import com.skyfart.utils.skyblock.dungeon.Floor
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalTypes
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalUtils
import com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler.RubixHandler
import com.skyfart.utils.skyblock.kuudraT5SplitsGroup
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import com.skyfart.utils.skyblock.dungeon.terminals.terminalhandler.TerminalHandler
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.Component
import net.minecraft.world.SimpleContainer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.ItemStack

/**
 * The packet audit of the self-test (`SKYFART_SELFTEST=packets`), in a fresh singleplayer world:
 *
 * 1. Opens `/sf dungeon`, `/sf kuudra` (every tab, a search, an expanded module) and `/sf dev`.
 *    Then the priority lists: dragging, saving, broken files, and what they decide. `menus` stops here.
 * 2. Records the packets of an idle client as the baseline, then turns on every Dungeons and Kuudra module with every
 *    option, goes through all pretended locations and plays the chat lines, titles and entities these modules react to.
 *    No packet may come from SkyFart, and no kind of packet may appear that the idle client does not send.
 * 3. Clicks the Perk Menu, the Spirit Leap menu and the terminals: first the mocks (nothing may be sent at all), then
 *    real menus opened by the singleplayer server (a removed perk sends nothing, one leap button sends one click).
 * 4. Prevent Misclick: every wrong click in every terminal and on every removed perk of real menus sends nothing, a right
 *    one sends one click.
 * 5. Rapid clicks: several right clicks in one tick, with wrong ones in between, before the server answered any.
 * 6. The Terminal Simulator, played through, and terminals with an unknown layout, which have to be left alone.
 * 7. Control: things that do send are seen by the monitor, and Mask Outbound Actions stops them.
 */
internal object PacketSelfTest {

    private class Step(val delay: Int, val run: () -> Unit)

    private val terminalsOnly = System.getenv("SKYFART_SELFTEST") == "terminals"

    /** Only the menus and the priority lists (`menus`). */
    private val menusOnly = System.getenv("SKYFART_SELFTEST") == "menus"

    private val steps = ArrayList<Step>()
    private var index = 0
    private var waited = 0
    private val previous = HashMap<Module, Boolean>()

    private val phase1: List<Module>
        get() = ModuleManager.modules.values.filter { it.category == Category.DUNGEONS || it.category == Category.KUUDRA } - Addon.all.flatMap { it.modules }.toSet()

    private var baseline: Map<Pair<String, String?>, Int> = emptyMap()

    /** Runs one tick. True when everything is done. */
    fun step(): Boolean {
        if (steps.isEmpty()) plan()
        mc.gui.toastManager().clear()
        val next = steps.getOrNull(index) ?: return true
        if (waited++ < next.delay) return false
        waited = 0
        index++
        next.run()
        return false
    }

    private fun after(ticks: Int, run: () -> Unit) {
        steps += Step(ticks, run)
    }

    // --- the plan

    private fun plan() {
        after(40) {
            for (module in phase1) {
                previous[module] = module.switchedOn
                if (module.switchedOn) module.toggle()
            }
            for (category in listOf(Category.DUNGEONS, Category.KUUDRA)) ModuleManager.pause(category, false)
            DevTools.picked = DevTools.Location.REAL
            PacketMonitor.restore(log = false, logVanilla = false, mask = false)
            serverCommand("gamemode spectator @p")
            serverCommand("gamerule spawn_mobs false")
        }
        if (!terminalsOnly) {
            menus()
            priorities()
            personalBests()
        }
        if (menusOnly) {
            after(5) { restoreModules() }
            after(5) {}
            return
        }
        after(20) { PacketMonitor.startRecording() }
        after(BASELINE_TICKS) {
            baseline = PacketMonitor.stopRecording()
            table("idle client, every Dungeons and Kuudra module off", baseline)
        }
        if (terminalsOnly) after(5) {
            for (module in listOf(TerminalSolver, RemovePerks, LeapMenu)) if (!module.enabled) module.toggle()
            serverCommand("gamemode creative @p")
            DevTools.picked = DevTools.Location.F7
        } else stimuli()
        mocks()
        realMenus()
        misclicks()
        rapidClicks()
        simulator()
        unknownLayouts()
        if (!terminalsOnly) control()
        after(5) { restoreModules() }
        after(5) {}
    }

    private fun restoreModules() {
        DevTools.picked = DevTools.Location.REAL
        for (module in phase1) if (module.enabled != (previous[module] ?: false)) module.toggle()
    }

    /** The order lists of Wither Dragons and Pre-Spot Alert, and the files they and the animation presets are read from. */
    private fun priorities() {
        val presets = ItemAnimations.readPresets("""{"Mine":{"x":0.5},"gone":null,"odd":[1],"bad":{"x":"left"},"_deletedDefaults":["Small",null,{}]}""")
        after(1) {
            check("animation presets: broken entries are skipped: $presets", presets.first.keys == setOf("mine") && presets.first["mine"]?.x == 0.5f && presets.second == setOf("small"))
            check("animation presets: an empty file holds none", listOf("", "  ", "null", "{}").all { text -> ItemAnimations.readPresets(text).let { it.first.isEmpty() && it.second.isEmpty() } })
            check("animation presets: deleted ones may be null", ItemAnimations.readPresets("""{"_deletedDefaults":null}""").second.isEmpty())
        }
        val dropdown = WitherDragons.settings.getValue(WitherDragons.PRIORITY) as DropdownSetting
        val mode = WitherDragons.settings.getValue("Priority Mode") as SelectorSetting<*>
        val crates = NoPre.settings.getValue("Crate Priority") as SelectorSetting<*>
        fun order(module: Module, name: String) = module.settings.getValue(name) as OrderSetting<*>
        val dragons = order(WitherDragons, "Priority Order")
        val triangle = order(NoPre, "Order from Triangle")
        fun pick(dragon: WitherDragonsEnum, other: WitherDragonsEnum, clazz: DungeonClass, power: Double = 20.0) = DragonPriority.pick(listOf(dragon, other), clazz, power)

        for ((screen, module, list) in listOf(Triple(DungeonScreen, WitherDragons, dragons), Triple(KuudraScreen, NoPre, triangle))) {
            after(5) {
                dropdown.value = true
                // Both on My Order.
                if (module === WitherDragons) repeat(2) { mode.cycle() } else crates.cycle()
                list.expanded = true
                screen.open()
                screen.search = module.name
            }
            after(5) { if (!screen.isExpanded(module)) click(screen, module, switch = false) }
            after(20) {
                screenshot("${module.name}: ${list.name}")
                val before = list.value
                val rows = rowsOf(screen, list)
                check("${list.name}: the list is on the screen", rows != null)
                val (x, top, bottom) = rows ?: return@after
                val row = (bottom - top) / before.size
                screen.mouseClicked(press(x, top + row * 0.5), false)
                screen.mouseDragged(press(x, top + row * 2.5), 0.0, row * 2)
                screen.mouseReleased(press(x, top + row * 2.5))
                check("${list.name}: dragging the first row to the third: ${list.value}", list.value == listOf(before[1], before[2], before[0]) + before.drop(3))
                val gson = Gson()
                val moved = list.value
                val json = list.write(gson)
                list.reset()
                list.read(json, gson)
                check("${list.name}: saved and read again: $json", list.value == moved)
                list.read(JsonParser.parseString("""["${before[2]}",null,"Nothing",{},"${before[2]}"]"""), gson)
                check("${list.name}: unknown names are ignored and missing ones go last: ${list.value}", list.value == listOf(before[2]) + (before - before[2]))
                list.read(JsonNull.INSTANCE, gson)
                list.reset()
                check("${list.name}: reset", list.value == before)
            }
            // Between whole pixels every nested node is moved onto them, most of all while lists open and close. That
            // used to overflow the matrix stack (16).
            for (step in 0 until SCALES) after(1) {
                screen.scaleTo(0.6f + step * 0.00625f)
                if (step == SCALES / 2) {
                    screen.search = ""
                    screen.tab = screen.tabs.first { module in it.modules }
                }
                if (step % 5 == 0) list.expanded = !list.expanded
                if (step % 13 == 0) dropdown.value = !dropdown.value
            }
            after(2) { check("${module.name} is drawn at $SCALES scales", mc.gui.screen() === screen) }
            after(2) { mc.gui.setScreen(null) }
        }
        after(2) {
            val (red, orange, green, blue, purple) = WitherDragonsEnum.entries
            mode.cycle() // My Order -> Standard
            val archers = listOf(DungeonClass.ARCHER, DungeonClass.TANK)
            val berserks = listOf(DungeonClass.BERSERK, DungeonClass.HEALER, DungeonClass.MAGE)
            fun follows(clazz: DungeonClass, order: List<WitherDragonsEnum>) =
                order.indices.all { i -> order.drop(i + 1).all { pick(order[i], it, clazz) == order[i] && pick(it, order[i], clazz) == order[i] } }
            check("standard: Archer and Tank go Purple, Blue, Red, Green, Orange", archers.all { follows(it, listOf(purple, blue, red, green, orange)) })
            check("standard: Berserk, Healer and Mage go Orange, Green, Red, Blue, Purple", berserks.all { follows(it, listOf(orange, green, red, blue, purple)) })
            val solo = WitherDragons.settings.getValue("Purple Solo Debuff") as SelectorSetting<*>
            solo.cycle()
            check("standard: Solo Debuff on Healer swaps Tank and Healer for Purple", pick(blue, purple, DungeonClass.TANK) == blue && pick(blue, purple, DungeonClass.HEALER) == purple && pick(red, green, DungeonClass.TANK) == red)
            solo.reset()
            WitherDragons.settings.getValue("Normal Power").let { it as NumberSetting<*> }.read(JsonPrimitive(25), Gson())
            check("standard: without the power everyone takes the list's first", DungeonClass.entries.all { pick(green, red, it) == red })
            WitherDragons.settings.getValue("Normal Power").reset()
            mode.reset()
            repeat(2) { mode.cycle() }
            dragons.move(4, 0)
            check("my order: the list decides", DungeonClass.entries.all { pick(red, green, it) == green })
            check("my crate order: the first one that is not missing", NoPre.cratePriority(Supply.X, Supply.Triangle) == "Go Shop" && NoPre.cratePriority(Supply.Shop, Supply.Triangle) == "Go X Cannon")
            check("my crate order: Square is placed on the missing one", NoPre.cratePriority(Supply.xCannon, Supply.X) == "Go Square, place on X Cannon")
            crates.reset()
            check("standard crate order", NoPre.cratePriority(Supply.Shop, Supply.Slash) == "Go Square, place on Shop" && NoPre.cratePriority(Supply.Square, Supply.Triangle) == "Go Shop")
            mode.reset()
            dragons.reset()
            dropdown.reset()
            dragons.expanded = false
            triangle.expanded = false
        }
    }

    /** `/pb`, `/pbdungeons` and `/pbkuudra`, typed, with no times and with some. */
    private fun personalBests() {
        val f7 = DungeonSplits.personalBests[Floor.F7.ordinal]
        val m7 = DungeonSplits.personalBests[Floor.M7.ordinal]
        val t5 = KuudraSplits.personalBests[4]
        val bests = DungeonSplits.personalBests + KuudraSplits.personalBests + listOf(TerminalTimes.terminalPBs, MaxorCrystals.best, WitherDragons.dragonPBs)
        val before = bests.associateWith { it.times.toMap() }
        val names = SplitsManager.splitsOf(Floor.F7).map { it.name.drop(2) }
        fun lines() = (mc.gui.hud.chat as ChatComponentAccessor).skyfartAllMessages.map { it.content().string.replace(Regex("§."), "") }
        fun typed(command: String, name: String, test: (List<String>) -> Boolean) {
            after(5) {
                mc.gui.hud.chat.clearMessages(false)
                val source = mc.connection!!.suggestionsProvider as FabricClientCommandSource
                ClientCommands.getActiveDispatcher()!!.execute(command, source)
            }
            after(5) {
                screenshot("/$command $name")
                val lines = lines()
                check("/$command ($name): $lines", test(lines))
            }
        }
        after(1) {
            bests.forEach { it.reset() }
            check("splits: F7 ends with Necron, M7 with the dragons: $names", names.takeLast(2) == listOf("Necron", "Total") && SplitsManager.splitsOf(Floor.M7).size == names.size + 1)
        }
        typed("pb", "hint") { lines -> listOf("/pbdungeons", "/pbkuudra").all { command -> lines.any { command in it } } }
        typed("pbdungeons", "empty") { lines -> lines.any { "No runs yet" in it } }
        typed("pbkuudra", "empty") { lines -> lines.any { "No runs yet" in it } }
        after(1) {
            SplitsManager.splitsOf(Floor.F7).forEachIndexed { i, split -> f7.set(split.name, if (split.name.endsWith("Total")) 312.45f else 12.5f + i * 7) }
            f7.set(SplitsManager.BOSS_ENTRY, 98.2f)
            SplitsManager.splitsOf(Floor.M7).forEachIndexed { i, split -> m7.set(split.name, if (split.name.endsWith("Total")) 405.1f else 14.25f + i * 8) }
            kuudraT5SplitsGroup.forEachIndexed { i, split -> t5.set(split.name, if (split.name == "Total") 92.3f else 9.5f + i) }
            t5.set(KuudraSplits.SUPPLY, 11.75f)
            TerminalTypes.entries.forEachIndexed { i, type -> TerminalTimes.terminalPBs.set(type.name, 2.5f + i) }
            MaxorCrystals.best.set("Crystal", 3.2f)
            WitherDragons.dragonPBs.set("Purple", 1.35f)
        }
        typed("pbdungeons", "with times") { lines ->
            lines.any { "F7 Total 5m 12.45s" in it && "Boss Entry 1m 38.20s" in it } && lines.any { "M7 Total 6m 45.10s" in it && "Dragons" in it } &&
                lines.any { "Terminals" in it && "Correct All Panes 2.50s" in it && "Melody" in it } && lines.any { "Dragons killed Purple 1.35s" in it }
        }
        typed("pbdungeons f7", "with times") { lines -> lines.size >= names.size + 3 && listOf("Portal", "Boss Entry", "Maxor", "Necron", "Total Run").all { label -> lines.any { "$label: " in it } } && lines.none { "Dragons" in it } }
        typed("pbdungeons M7", "with times") { lines -> lines.any { " Dragons: " in it } }
        typed("pbdungeons f9", "no such floor") { lines -> lines.any { "No floor" in it } }
        typed("pbkuudra", "with times") { lines -> lines.any { "T5 Total 1m 32.30s" in it && "Fastest Supply 11.75s" in it } }
        typed("pbkuudra t5", "with times") { lines -> listOf("Supplies", "Build", "Stun", "DPS", "Kill", "Total Run").all { label -> lines.any { "$label: " in it } } }
        typed("pbkuudra 1", "no times for this tier") { lines -> lines.any { "Stun & DPS: -" in it } }
        typed("sf pbkuudra t5", "through /sf") { lines -> lines.any { "Total Run: 1m 32.30s" in it } }
        after(1) {
            for ((best, times) in before) {
                best.reset()
                times.forEach(best::set)
            }
            mc.gui.hud.chat.clearMessages(false)
        }
    }

    private fun press(x: Double, y: Double) = MouseButtonEvent(x, y, MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0))

    /** A point left in [list] on the screen, with its top and bottom. */
    private fun rowsOf(screen: ModuleMenuScreen, list: OrderSetting<*>): Triple<Double, Double, Double>? {
        for (x in 0 until screen.width step 5) {
            val hits = (0 until screen.height * 4).map { it / 4.0 }.filter { screen.hitAt(x.toDouble(), it) === list }
            if (hits.isNotEmpty()) return Triple(x + 5.0, hits.first(), hits.last() + 0.25)
        }
        return null
    }

    private fun menus() {
        for ((screen, category) in listOf(DungeonScreen to Category.DUNGEONS, KuudraScreen to Category.KUUDRA)) {
            val name = category.name
            after(5) {
                val all = ModuleManager.modules.values.filter { it.category == category }
                val missing = all.filter { it !in screen.modules }.map { it.name }
                check("$name menu has all ${all.size} modules once (missing: $missing)", missing.isEmpty() && screen.modules.size == all.size && screen.modules.toSet().size == all.size)
                check("$name is not in the ClickGUI", all.none { it.inClickGui } && Category.panels.size == 6)
                val long = tooLong(screen)
                check("$name menu: every name fits: $long", long.isEmpty())
                for (tab in screen.tabs) tab.modules.first().toggle()
                screen.open()
            }
            for (tab in screen.tabs) {
                after(5) { screen.tab = tab }
                after(15) {
                    check("$name menu open on ${tab.title}", mc.gui.screen() === screen)
                    screenshot("$name: ${tab.title}")
                }
            }
            after(5) { screen.tab = screen.tabs.first() }
            after(5) {
                val module = screen.tab.modules.first()
                clickFirstModule(screen, switch = false)
                check("$name menu: a click on a card shows its settings", screen.isExpanded(module))
            }
            after(15) {
                screenshot("$name: first card open")
                clickFirstModule(screen, switch = false)
                check("$name menu: another click hides them", !screen.isExpanded(screen.tab.modules.first()))
            }
            after(2) {
                val module = screen.tabs.first().modules.first()
                val before = module.enabled
                if (before) clickFirstModule(screen, switch = true)
                clickFirstModule(screen, switch = true)
                check("$name menu: the switch turns ${module.name} on and shows its settings", module.enabled && screen.isExpanded(module))
                clickFirstModule(screen, switch = true)
                check("$name menu: the switch turns ${module.name} off and hides them", !module.enabled && !screen.isExpanded(module))
                if (before) module.toggle()
                val on = screen.modules.filter { it.enabled }
                val marked = screen.modules.take(2)
                if (on.isEmpty()) marked.forEach { it.toggle() }
                screen.master = false
                val off = screen.modules.none { it.enabled } && screen.modules.filter { it.switchedOn } == on.ifEmpty { marked }
                screen.master = true
                check("$name menu: the Master Switch stops everything, then the same modules run", off && screen.modules.filter { it.enabled } == on.ifEmpty { marked })
                if (on.isEmpty()) marked.forEach { it.toggle() }
                screen.search = "color"
            }
            after(15) { screenshot("$name: search") }
            after(2) {
                mc.gui.setScreen(null)
                for (tab in screen.tabs) tab.modules.first().toggle()
            }
        }
        after(5) { DevScreen.open() }
        after(15) {
            check("/sf dev open", mc.gui.screen() === DevScreen)
            screenshot("developer tools")
            mc.gui.setScreen(null)
        }
    }

    private fun stimuli() {
        after(5) {
            for (module in phase1) {
                if (!module.enabled) module.toggle()
                for (setting in module.settings.values) when (setting) {
                    is BooleanSetting -> setting.value = true
                    is HUDSetting -> setting.value.enabled = true
                }
            }
            check("every Dungeons and Kuudra module is on (${phase1.size})", phase1.all { it.enabled })
            PacketMonitor.startRecording()
        }

        // F7: each boss phase is a height.
        after(5) {
            DevTools.picked = DevTools.Location.F7
            check("pretending F7", SkyBlockLocation.inSkyBlock && SkyBlockLocation.inDungeon && DungeonUtils.inDungeons && DungeonUtils.isFloor(7) && !KuudraUtils.inKuudra)
            team("Cleared: 47% (180)")
            serverCommand("tp @p -100 80 -100")
        }
        after(20) {
            entities()
            say(
                "Starting in 1 second.", "[NPC] Mort: Here, I found this map when I first entered the dungeon.",
                "[BOSS] The Watcher: Oh.. hello?", "[BOSS] The Watcher: Let's see how you can handle this.", "[BOSS] The Watcher: You have proven yourself. You may pass.",
                "Tester has obtained Wither Key!", "A Wither Key was picked up!", "Tester opened a WITHER door!", "The BLOOD DOOR has been opened!",
                "A Prince falls. +1 Bonus Score", "A Bat has been slain. +1 Bonus Score", "Party > [MVP+] Tester: Mimic Killed!", "That chest is locked!",
                " ☠ Tester was killed by Zombie and became a ghost.", "PUZZLE SOLVED! Tester wasn't fooled by Bob! Good job!",
            )
        }
        after(10) { serverCommand("tp @p 73 225 40") }
        after(40) {
            check("in the F7 boss room", DungeonUtils.inBoss)
            say(
                "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!", "1/2 Energy Crystals are now active!", "Tester picked up an Energy Crystal!", "[BOSS] Maxor: YOU TRICKED ME!",
                "[BOSS] Storm: Pathetic Maxor, just like expected.", "[BOSS] Storm: ENERGY HEED MY CALL!", "[BOSS] Storm: I should have known that I stood no chance.",
            )
            entities()
        }
        after(20) { serverCommand("tp @p 100 120 50") }
        after(20) {
            say(
                "[BOSS] Goldor: Who dares trespass into my domain?", "Tester activated a terminal! (1/7)", "Tester completed a device! (2/7)", "Tester activated a lever! (7/7)",
                "The gate has been destroyed!", "The Core entrance is opening!", "Party > [MVP+] Tester: Melody 50%",
            )
            entities()
            screenshot("F7 phase 3 with every module on")
        }
        after(20) { serverCommand("tp @p 54 65 76") }
        after(10) { say("[BOSS] Necron: You went further than any human before, congratulations.", "[BOSS] Necron: All this, for nothing...") }
        after(20) { serverCommand("tp @p 54 20 76") }
        after(20) {
            entities()
            serverCommand("execute at @p run particle enchant 27 18 60 1 1 1 1 20")
            serverCommand("execute at @p run playsound minecraft:entity.wolf.death master @p ~ ~ ~ 1 1.49")
            say("[BOSS] Wither King: You... again?")
        }
        after(20) { screenshot("F7 phase 5 with every module on") }

        // Kuudra T5, every phase.
        after(5) {
            DevTools.picked = DevTools.Location.T5
            check("pretending Kuudra T5", SkyBlockLocation.inKuudra && KuudraUtils.inKuudra && KuudraUtils.kuudraTier == 5 && !DungeonUtils.inDungeons)
            serverCommand("tp @p -102 82 -106")
        }
        after(20) {
            entities()
            say("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!", "[NPC] Elle: Not again!", "[NPC] Elle: Head over to the main platform, I will join you when I get a bite!", "Party > [MVP+] Tester: No Triangle!")
            serverCommand("title @p title \"§8[§a||||||||||§8] §a50%\"")
            serverCommand("item replace entity @p hotbar.0 with minecraft:chest")
        }
        after(15) { check("Kuudra phase 1", KuudraUtils.phase == 1) }
        after(5) { say("[NPC] Elle: OMG! Great work collecting my supplies!", "Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!", "Party > [MVP+] Tester: FRESH") }
        after(20) { say("[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!", "Tester has been eaten by Kuudra!", "Tester destroyed one of Kuudra's pods!", "Used Extreme Focus! (1200 Mana)") }
        after(20) {
            screenshot("Kuudra T5 with every module on")
            say("[NPC] Elle: POW! SURELY THAT'S IT! I don't think he has any more in him!", "                               KUUDRA DOWN!")
        }
        after(20) { check("Kuudra phase 4", KuudraUtils.phase == 4) }

        after(5) {
            DevTools.picked = DevTools.Location.GARDEN
            check("pretending The Garden", SkyBlockLocation.inGarden && !DungeonUtils.inDungeons && !KuudraUtils.inKuudra && SkyBlockLocation.zone == "The Garden")
        }
        after(20) {}
        for (location in DevTools.Location.entries) {
            after(1) { DevTools.picked = location }
            after(5) {
                if (location.floor == null) Unit
                else if (DungeonListener.floor != location.floor) check("pretending ${location.label}", false)
            }
        }
        after(20) {
            val sent = PacketMonitor.stopRecording()
            table("every module on, every location, with triggers", sent)
            val own = sent.filterKeys { it.second != null }
            check("no packet sent by SkyFart (${sent.values.sum()} sent by the game): $own", own.isEmpty())
            // Teleporting is this test's doing; the game answers it.
            val new = sent.keys.map { it.first }.toSet() - baseline.keys.map { it.first }.toSet() - setOf("AcceptTeleportation", "MovePlayer", "ChunkBatchReceived", "PlayerInput", "PlayerAbilities")
            check("no kind of packet the idle client does not send: $new", new.isEmpty())
            serverCommand("gamemode creative @p")
            serverCommand("kill @e[type=!player]")
            DevTools.picked = DevTools.Location.F7
        }
    }

    private fun mocks() {
        after(20) {
            PacketMonitor.startRecording()
            (RemovePerks.settings["Hide Completely"] as BooleanSetting).value = false
            (LeapMenu.settings["Only Classes"] as BooleanSetting).value = false
        }
        for (mock in MockMenus.terminals) {
            after(5) {
                MockMenus.melodyFrozen = true
                MockMenus.open(mock)
                MockMenus.melodyNote = MockMenus.melodyColumn
            }
            after(10) {
                val term = TerminalUtils.currentTerm
                val size = term?.solution?.size ?: 0
                check("test terminal ${mock.label} is solved ($size clicks)", size > 0)
                screenshot("test terminal ${mock.label}")
                val slot = allClicks().firstOrNull { (slot, button) -> button == 0 && term?.canClick(slot, button) == true }?.first ?: term?.solution?.firstOrNull() ?: 0
                click(0)
                check("test terminal ${mock.label}: a wrong click is stopped", MockMenus.clicks.isEmpty())
                click(slot, if (term?.canClick(slot, 0) == true) 0 else 1)
                check("test terminal ${mock.label}: one click, yours", MockMenus.clicks == listOf(slot to null))
            }
            after(2) { mc.gui.screen()?.onClose() }
        }
        after(5) { MockMenus.open(MockMenus.Mock.PERKS) }
        after(10) {
            screenshot("test Perk Menu")
            click(10)
            click(16)
            check("test Perk Menu: clicks on removed perks go nowhere", MockMenus.clicks.isEmpty())
            click(19)
            check("test Perk Menu: other perks still work", MockMenus.clicks == listOf(19 to null))
            mc.gui.screen()?.onClose()
        }
        after(5) { MockMenus.open(MockMenus.Mock.LEAP) }
        after(10) {
            screenshot("test Spirit Leap")
            clickLeapButton()
            check("test Spirit Leap: one button, one click (${MockMenus.clicks})", MockMenus.clicks == listOf(MockMenus.LEAP_FIRST to "LeapMenu"))
            mc.gui.screen()?.onClose()
        }
        after(5) {
            val sent = PacketMonitor.stopRecording()
            table("test menus", sent)
            check("the test menus send nothing: ${actions(sent)}", actions(sent).isEmpty())
        }
    }

    private fun realMenus() {
        after(5) { openReal(MockMenus.Mock.PERKS) }
        after(15) {
            check("the server opened a Perk Menu", (mc.gui.screen() as? AbstractContainerScreen<*>)?.let { it.title.string == "Perk Menu" && it !is MockScreen } == true)
            PacketMonitor.startRecording()
            click(10)
            click(11)
            click(16)
            val sent = PacketMonitor.stopRecording()
            check("real Perk Menu: three clicks on removed perks send nothing: $sent", sent.isEmpty())
            PacketMonitor.startRecording()
            click(19)
            val other = PacketMonitor.stopRecording()
            check("real Perk Menu: a click on another perk is one normal click: $other", other == mapOf(("ContainerClick" to null) to 1))
            mc.player?.closeContainer()
        }
        after(10) { openReal(MockMenus.Mock.LEAP) }
        after(15) {
            PacketMonitor.startRecording()
            clickLeapButton()
            clickLeapButton() // a double click leaps once
            val sent = PacketMonitor.stopRecording()
            check("real Spirit Leap: one button sends exactly one click: $sent", sent == mapOf(("ContainerClick" to "LeapMenu") to 1))
        }
    }

    /** Every wrong click on menus opened by the singleplayer server: none may be sent, and the right ones must be. */
    private fun misclicks() {
        for (mock in MockMenus.terminals) {
            after(5) {
                mc.player?.closeContainer()
                MockMenus.melodyFrozen = true
                MockMenus.melodyColumn = 3
                MockMenus.melodyNote = 1
            }
            if (mock == MockMenus.Mock.MELODY) {
                after(5) { openReal(mock) }
                after(15) {
                    val (clicks, sent) = clickAll { _, _ -> true }
                    check("misclick: Melody off the target column, $clicks clicks send nothing: $sent", clicks > 100 && sent.isEmpty())
                    mc.player?.closeContainer()
                    MockMenus.melodyNote = MockMenus.melodyColumn
                }
            }
            after(5) { openReal(mock) }
            after(15) {
                val terminal = TerminalUtils.currentTerm ?: return@after check("misclick: ${mock.label} is open", false)
                val (clicks, sent) = clickAll { slot, button -> !terminal.canClick(slot, button) }
                check("misclick: ${mock.label}, $clicks wrong clicks send nothing: $sent", clicks > 100 && sent.isEmpty())

                // A right one, once. Rubix panes can need more than one.
                val (slot, button) = rightClicks(terminal).first { (slot, _) -> mock != MockMenus.Mock.RUBIX || terminal.solution.count { it == slot } == 1 }
                PacketMonitor.startRecording()
                click(slot, button)
                if (mock != MockMenus.Mock.MELODY) click(slot, button)
                val right = PacketMonitor.stopRecording()
                check("misclick: ${mock.label}, a right click is sent${if (mock == MockMenus.Mock.MELODY) "" else ", the same one again is not"}: $right", right == ONE_CLICK)
            }
            after(5) { mc.player?.closeContainer() }
            after(5) { openReal(mock) }
            after(15) {
                val terminal = TerminalUtils.currentTerm ?: return@after check("misclick: ${mock.label} is open", false)
                val prevent = TerminalSolver.settings["Prevent Misclick"] as BooleanSetting
                prevent.value = false
                PacketMonitor.startRecording()
                click(allClicks().first { (slot, button) -> !terminal.canClick(slot, button) }.first)
                val sent = PacketMonitor.stopRecording()
                prevent.value = true
                check("misclick: ${mock.label}, with the setting off a wrong click is sent: $sent", sent == ONE_CLICK)
            }
        }

        // A left click on a pane at -1 is sent as the left click it is, and turns the pane four times until it is done.
        var pane = -1
        after(5) { mc.player?.closeContainer() }
        after(5) {
            MockMenus.taken = 0
            openReal(MockMenus.Mock.RUBIX)
        }
        after(15) {
            val terminal = TerminalUtils.currentTerm ?: return@after check("rubix: the terminal is open", false)
            pane = terminal.solution.firstOrNull { slot -> terminal.canClick(slot, 1) && terminal.solution.count { it == slot } == 1 } ?: return@after check("rubix: there is a pane at -1", false)
            val numbers = ArrayList<Int>()
            PacketMonitor.startRecording()
            repeat(4) {
                click(pane)
                numbers += (terminal as RubixHandler).remaining(pane)
            }
            click(pane)
            val sent = PacketMonitor.stopRecording()
            check("rubix: four left clicks on a pane at -1 are sent and count $numbers, a fifth is stopped: $sent", sent.values.sum() == 4 && numbers == listOf(-2, 2, 1, 0))
        }
        after(15) {
            val terminal = TerminalUtils.currentTerm
            check("rubix: the server took all four and the pane is done", MockMenus.taken == 4 && terminal != null && pane !in terminal.solution)
        }

        @Suppress("UNCHECKED_CAST")
        val role = RemovePerks.settings["Role"] as SelectorSetting<RemovePerks.Role>
        val custom = RemovePerks.settings["Custom Perks"] as StringSetting
        for (option in RemovePerks.Role.entries) {
            after(5) { mc.player?.closeContainer() }
            after(5) {
                role.value = option
                custom.value = "multishot, "
                openReal(MockMenus.Mock.PERKS)
            }
            after(15) {
                val stunner = option == RemovePerks.Role.STUNNER
                val removed = (10..15) + listOf(21) + if (stunner) emptyList() else listOf(16)
                val (clicks, sent) = clickAll { slot, _ -> slot in removed }
                check("misclick: perks as $option, $clicks clicks on ${removed.size} removed perks (one custom) send nothing: $sent", clicks == removed.size * 2 && sent.isEmpty())
                PacketMonitor.startRecording()
                click(if (stunner) 16 else 19)
                val right = PacketMonitor.stopRecording()
                check("misclick: perks as $option, a kept perk is sent: $right", right == ONE_CLICK)
            }
        }
        after(5) {
            custom.value = ""
            MockMenus.melodyFrozen = false
        }
    }

    /** Right clicks in a row without waiting for the server, with every answer showing an older state than the last click. */
    private fun rapidClicks() {
        val terminals = MockMenus.terminals - MockMenus.Mock.MELODY
        val prediction = TerminalSolver.settings["Click Prediction"] as BooleanSetting
        for (predict in listOf(true, false)) for (mock in terminals) {
            val label = "rapid: ${mock.label}, prediction ${if (predict) "on" else "off"}"
            var made = 0
            after(5) { mc.player?.closeContainer() }
            after(15) {
                prediction.value = predict
                MockMenus.taken = 0
                MockMenus.ignored = 0
                made = 0
                openReal(mock)
            }
            after(15) {
                val (right, wrong, sent) = burst(BUFFER)
                made = right
                check("$label, $right right clicks in one tick are all sent, $wrong wrong ones in between are not: $sent", right >= 2 && wrong == right && sent == right)
            }
            // The answers to the first clicks are arriving now, and more clicks are made at the same time.
            repeat(12) {
                after(1) {
                    val (right, _, sent) = burst(1)
                    made += right
                    if (sent != right) check("$label, a right click is sent while the server answers", false)
                }
            }
            after(10) {
                check("$label, the server took all $made clicks (ignored ${MockMenus.ignored})", made > 0 && MockMenus.taken == made && MockMenus.ignored == 0)
                check("$label, the terminal is done", allClicks().none { (slot, button) -> TerminalUtils.currentTerm?.canClick(slot, button) != false })
            }
        }
        after(5) {
            prediction.value = true
            mc.player?.closeContainer()
        }

        // The server answers the first of five clicks with a new window. Later it turns out that it lost the other four.
        val numbers = MockMenus.Mock.NUMBERS
        var slots = emptyList<Int>()
        after(15) {
            MockMenus.deaf = true
            MockMenus.open(numbers)
        }
        after(5) {
            val menu = (mc.gui.screen() as AbstractContainerScreen<*>).menu
            slots = TerminalUtils.currentTerm?.solution?.toList().orEmpty()
            check("Numbers has 10 numbers, in order: ${slots.map { menu.slots[it].item.count }}", slots.map { menu.slots[it].item.count } == (1..10).toList())
            burst(BUFFER)
            check("rapid: five clicks are on their way", MockMenus.clicks.map { it.first } == slots.take(BUFFER))
            val items = (0 until numbers.rows * 9).associateWith { menu.slots[it].item.copy() }
            MockMenus.reopen(numbers, items + (slots[0] to MockMenus.answer(numbers, { items.getValue(it) }, slots[0], 0)!!))
        }
        after(5) {
            MockMenus.clicks.clear()
            for (slot in slots - slots[BUFFER]) click(slot)
            check("rapid: in the new window all other numbers are still blocked", MockMenus.clicks.isEmpty())
            click(slots[BUFFER])
            check("rapid: in the new window the sixth number can be clicked at once", MockMenus.clicks.map { it.first } == listOf(slots[BUFFER]))
        }
        after(60) {
            check("rapid: clicks the server lost can be made again", TerminalUtils.currentTerm?.solution == slots.drop(1))
            MockMenus.deaf = false
            mc.gui.screen()?.onClose()
        }

        // Melody: each of the three rows, on time.
        after(5) {
            MockMenus.melodyFrozen = true
            MockMenus.open(MockMenus.Mock.MELODY)
        }
        for (row in 1..3) after(5) {
            val menu = (mc.gui.screen() as AbstractContainerScreen<*>).menu
            MockMenus.clicks.clear()
            MockMenus.melodyNote = MockMenus.melodyColumn % 5 + 1
            MockMenus.melodyUpdate(mc.gui.screen() as MockScreen)
            click(row * 9 + 7)
            check("Melody row $row: too early is blocked", MockMenus.clicks.isEmpty())
            MockMenus.melodyNote = MockMenus.melodyColumn
            MockMenus.melodyUpdate(mc.gui.screen() as MockScreen)
            for (other in (1..4) - row) click(other * 9 + 7)
            check("Melody row $row: the other buttons are blocked", MockMenus.clicks.isEmpty())
            click(row * 9 + 7)
            check("Melody row $row of 3: on time is sent (button ${menu.slots[row * 9 + 7].item.hoverName.string})", MockMenus.clicks.map { it.first } == listOf(row * 9 + 7))
        }
        after(5) {
            MockMenus.melodyFrozen = false
            mc.gui.screen()?.onClose()
        }
    }

    /** Solves every terminal of the simulator with the solver's help, once without and once with a high ping. */
    private fun simulator() {
        var scale = 0
        for (ping in listOf(0, 200)) {
            after(5) {
                scale = mc.window.guiScale
                TerminalSolver.simulatorPing = ping
                TerminalSolver.simulatorPBs.reset()
                MockMenus.melodyFrozen = true
                PacketMonitor.startRecording()
                TerminalSimulator.open()
            }
            after(5) { if (ping == 0) screenshot("simulator: start menu") }
            for ((slot, mock) in listOf(10, 11, 12, 14, 15, 16).zip(listOf(MockMenus.Mock.PANES, MockMenus.Mock.RUBIX, MockMenus.Mock.NUMBERS, MockMenus.Mock.STARTS_WITH, MockMenus.Mock.SELECT, MockMenus.Mock.MELODY))) {
                val label = "simulator: ${mock.label} at ${ping}ms"
                val melody = mock == MockMenus.Mock.MELODY
                after(5) { click(slot) }
                after(8) {
                    val terminal = TerminalUtils.currentTerm
                    check("$label opens with the known layout, GUI scale ${mc.window.guiScale} (was $scale)", terminal != null && !terminal.unsupported && mc.window.guiScale == scale)
                    if (ping == 0) screenshot("simulator: ${mock.label}")
                }
                repeat(if (melody) 3 else 5) {
                    after(6) {
                        if (melody) {
                            MockMenus.melodyNote = MockMenus.melodyColumn
                            (mc.gui.screen() as? MockScreen)?.let { MockMenus.melodyUpdate(it) }
                        }
                        burstSimulator(if (melody) 1 else 10)
                    }
                }
                after(8) {
                    val best = TerminalSolver.simulatorPBs.get(mock.id)
                    check("$label is solved, back in the start menu, best time $best", (mc.gui.screen() as? MockScreen)?.mock == MockMenus.Mock.SIMULATOR && best != null)
                }
            }
            after(2) {
                mc.gui.screen()?.onClose()
                val sent = PacketMonitor.stopRecording().filterKeys { it.first == "ContainerClick" || it.second != null }
                check("simulator: nothing is sent at ${ping}ms: $sent", sent.isEmpty())
                TerminalSolver.simulatorPing = 0
                TerminalSolver.simulatorPBs.reset()
                MockMenus.melodyFrozen = false
            }
        }
    }

    /** Up to [count] right clicks at once. A solved terminal closes in between. */
    private fun burstSimulator(count: Int) {
        repeat(count) {
            val terminal = TerminalUtils.currentTerm ?: return
            val (slot, button) = rightClicks(terminal).firstOrNull() ?: return
            click(slot, button)
        }
    }

    /** Terminals as they were before 0.27.2, or of another size: nothing may be solved, drawn or stopped in them. */
    private fun unknownLayouts() {
        fun unknown(name: String, mock: MockMenus.Mock, rows: Int = mock.rows, change: (Map<Int, ItemStack>) -> Map<Int, ItemStack> = { it }) {
            after(5) {
                MockMenus.deaf = true
                TerminalSimulator.roll(random = false)
                MockMenus.reopen(mock, change(MockMenus.contents(mock)), rows)
            }
            after(8) {
                val terminal = TerminalUtils.currentTerm
                val clicks = allClicks()
                MockMenus.clicks.clear()
                for ((slot, button) in clicks) click(slot, button)
                check("unknown layout, $name: not solved, and all ${clicks.size} clicks go through", terminal?.unsupported == true && terminal.solution.isEmpty() && MockMenus.clicks.size == clicks.size)
                if (name == "14 numbers") screenshot("unknown layout")
                mc.gui.screen()?.onClose()
            }
        }
        unknown("14 numbers", MockMenus.Mock.NUMBERS) { items ->
            val pane = items.values.first()
            (1..2).flatMap { row -> (1..7).map { row * 9 + it } }.zip((1..14).shuffled()).associate { (slot, number) -> slot to pane.copyWithCount(number) }
        }
        unknown("numbers in 5 rows", MockMenus.Mock.NUMBERS, 5)
        unknown("Melody with 4 rows", MockMenus.Mock.MELODY) { items ->
            items.filterKeys { it < 36 } + items.filterKeys { it >= 27 }.mapKeys { it.key + 9 }
        }
        unknown("panes one column to the left", MockMenus.Mock.PANES) { items -> items.mapKeys { it.key - 1 } }
        unknown("Rubix two columns to the right", MockMenus.Mock.RUBIX) { items -> items.mapKeys { it.key + 2 } }
        unknown("Select All in 5 rows", MockMenus.Mock.SELECT, 5)
        after(5) {
            MockMenus.deaf = false
            MockMenus.open(MockMenus.Mock.NUMBERS)
        }
        after(8) {
            check("after unknown layouts a normal terminal is solved again", TerminalUtils.currentTerm?.let { !it.unsupported && it.solution.size == 10 } == true)
            mc.gui.screen()?.onClose()
        }
    }

    /** Up to [count] right clicks at once, each after a wrong one. Returns how many right and wrong ones, and how many were sent. */
    private fun burst(count: Int): Triple<Int, Int, Int> {
        val terminal = TerminalUtils.currentTerm ?: return Triple(0, 0, 0)
        val before = MockMenus.clicks.size
        var right = 0
        var wrong = 0
        PacketMonitor.startRecording()
        while (right < count) {
            val next = rightClicks(terminal).firstOrNull() ?: break
            allClicks().filter { (slot, button) -> !terminal.canClick(slot, button) }.random().let { (slot, button) -> click(slot, button) }
            wrong++
            click(next.first, next.second)
            right++
        }
        val sent = PacketMonitor.stopRecording().filterKeys { it.first == "ContainerClick" }.values.sum()
        return Triple(right, wrong, sent + MockMenus.clicks.size - before)
    }

    private const val BUFFER = 5

    private val ONE_CLICK = mapOf(("ContainerClick" to null as String?) to 1)

    /** A left and a right click on every slot of the open menu, your inventory included. */
    private fun allClicks(): List<Pair<Int, Int>> {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return emptyList()
        return screen.menu.slots.indices.flatMap { listOf(it to 0, it to 1) }
    }

    /** The clicks that are right now. On negative Rubix panes the right click comes first, as a left click is only the long way. */
    private fun rightClicks(terminal: TerminalHandler): List<Pair<Int, Int>> =
        allClicks().filter { (slot, button) -> terminal.canClick(slot, button) }.let { clicks -> if (terminal.type == TerminalTypes.RUBIX) clicks.sortedByDescending { it.second } else clicks }

    /** Makes all clicks that match [pick]. Returns how many, and what was sent. */
    private fun clickAll(pick: (slot: Int, button: Int) -> Boolean): Pair<Int, Map<Pair<String, String?>, Int>> {
        val clicks = allClicks().filter { (slot, button) -> pick(slot, button) }
        PacketMonitor.startRecording()
        for ((slot, button) in clicks) click(slot, button)
        return clicks.size to PacketMonitor.stopRecording()
    }

    private fun control() {
        // The last leap took the head out of its slot.
        after(5) { mc.player?.closeContainer() }
        after(5) { openReal(MockMenus.Mock.LEAP) }
        after(15) {
            PacketMonitor.startRecording()
            InventoryButtons.run("skyfart_selftest")
            ServerStats.measurePing {}
            val sent = PacketMonitor.stopRecording()
            check("control: the monitor sees what features send: $sent", sent == mapOf(("ChatCommand" to "InventoryButtons") to 1, ("PingRequest" to "ServerStats") to 1))

            PacketMonitor.clear()
            PacketMonitor.mask = true
            PacketMonitor.startRecording()
            InventoryButtons.run("skyfart_selftest")
            ContainerHooks.clickSlot(MockMenus.LEAP_FIRST + 1)
            clickLeapButton()
            ServerStats.measurePing {}
            val masked = PacketMonitor.recent.filter { it.masked }.map { "${it.packet} (${it.origin})" }
            val leaked = PacketMonitor.stopRecording()
            check("mask: a command, two menu clicks and a ping are stopped: $masked", masked.size == 4)
            check("mask: nothing got through: $leaked", leaked.isEmpty())
            val sprint = AutoSprint.enabled
            if (!sprint) AutoSprint.toggle()
            check("mask: Auto Sprint does not hold the key", !AutoSprint.holdSprint(false, true))
            PacketMonitor.mask = false
            check("no mask: Auto Sprint holds the key", AutoSprint.holdSprint(false, true))
            if (!sprint) AutoSprint.toggle()
        }
        after(5) {
            screenshot("masked actions in chat")
            mc.player?.closeContainer()
            DungeonListener.leapTeammates = emptyList()
        }
    }

    // --- helpers

    private const val BASELINE_TICKS = 200
    private const val SCALES = 160

    private val gson = Gson()

    /** Every module's triggers are read from real messages of the singleplayer server. */
    private fun say(vararg lines: String) = lines.forEach { serverCommand("tellraw @a ${gson.toJson(it)}") }

    private fun team(text: String) {
        serverCommand("team add sf_test")
        serverCommand("team modify sf_test prefix ${gson.toJson(text)}")
    }

    private fun entities() {
        fun near(entity: String) = serverCommand("execute at @p run summon $entity")
        near("armor_stand ~2 ~ ~6 {CustomName:\"✯ Zombie 10,000❤\",CustomNameVisible:1b,NoGravity:1b}")
        near("armor_stand ~3 ~ ~6 {CustomName:\"PROGRESS: 55%\",CustomNameVisible:1b,NoGravity:1b}")
        near("armor_stand ~4 ~ ~6 {CustomName:\"Building Progress 60% (3 Players Helping)\",CustomNameVisible:1b,NoGravity:1b}")
        near("armor_stand ~5 ~ ~6 {CustomName:\"SUPPLIES\",CustomNameVisible:1b,NoGravity:1b}")
        near("zombie ~-2 ~ ~6 {NoAI:1b,NoGravity:1b}")
        near("enderman ~-4 ~ ~6 {NoAI:1b,NoGravity:1b,CustomName:\"Dinnerbone\"}")
        near("bat ~ ~ ~5 {NoAI:1b}")
        near("wither ~-8 ~ ~10 {NoAI:1b}")
        near("end_crystal ~8 ~ ~8")
        near("giant ~-12 ~ ~14 {NoAI:1b,NoGravity:1b,equipment:{mainhand:{id:\"minecraft:player_head\",count:1}}}")
        near("magma_cube ~ ~5 ~24 {Size:29,NoAI:1b,NoGravity:1b,Health:100000f,attributes:[{id:\"minecraft:max_health\",base:100000d}]}")
        near("item ~1 ~ ~3 {Item:{id:\"minecraft:ender_pearl\",count:1},NoGravity:1b}")
        near("ender_dragon ~ ~10 ~30")
    }

    private fun click(slot: Int, button: Int = 0) {
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return check("a menu is open", false)
        (screen as AbstractContainerScreenAccessor).skyfartSlotClicked(screen.menu.slots[slot], slot, button, ContainerInput.PICKUP)
    }

    /** A mouse press on the top left teammate, through the same event a real press posts. */
    private fun clickLeapButton() {
        val screen = mc.gui.screen() ?: return check("a menu is open", false)
        ScreenEvent.MouseClick(screen, MouseButtonEvent(screen.width * 0.4, screen.height * 0.4, MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0))).postAndCatch()
    }

    /** The same menu as a test one, but opened by the singleplayer server. */
    private fun openReal(mock: MockMenus.Mock) {
        if (mock == MockMenus.Mock.LEAP) DungeonListener.leapTeammates = LeapMenu.roleSorting(MockMenus.teammates).toList()
        TerminalSimulator.roll(random = false)
        val contents = MockMenus.contents(mock)
        val server = mc.singleplayerServer ?: return
        val uuid = mc.player!!.uuid
        server.execute {
            val container = SimpleContainer(mock.rows * 9)
            for (slot in 0 until mock.rows * 9) container.setItem(slot, contents[slot] ?: MockMenus.filler())
            server.playerList.getPlayer(uuid)?.openMenu(SimpleMenuProvider({ id, inventory, _ ->
                if (mock in MockMenus.terminals && mock != MockMenus.Mock.MELODY) MockMenus.terminal(mock, id, inventory, container) else MockMenus.menu(id, inventory, container)
            }, Component.literal(mock.title)))
        }
    }

    /** Clicks the header of the first card or its switch, wherever the menu drew it. */
    private fun clickFirstModule(screen: ModuleMenuScreen, switch: Boolean) = click(screen, screen.tab.modules.first(), switch)

    private fun click(screen: ModuleMenuScreen, module: Module, switch: Boolean) {
        for (y in 0 until screen.height step 3) for (x in 0 until screen.width step 3) {
            if (screen.targetAt(x.toDouble(), y.toDouble()) != ModuleMenuScreen.Target(module, switch)) continue
            val event = MouseButtonEvent(x.toDouble(), y.toDouble(), MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0))
            screen.mouseClicked(event, false)
            screen.mouseReleased(event)
            return
        }
        check("${screen.title.string} menu shows ${module.name}", false)
    }

    /** Names of settings and modules too long for their place in a card. */
    private fun tooLong(screen: ModuleMenuScreen): List<String> {
        val font = mc.font
        val row = ModuleMenuScreen.ROW
        return screen.modules.flatMap { module ->
            module.settings.values.filter { setting ->
                if (setting !is RenderableSetting<*> || setting.hidden) return@filter false
                val control = when (setting) {
                    is BooleanSetting -> 24
                    is HUDSetting -> 46
                    is ColorSetting -> 22
                    is DropdownSetting -> 15
                    is SelectorSetting<*> -> setting.options.maxOf { font.width(it.label) } + 12
                    is KeybindSetting -> 70
                    is NumberSetting<*> -> font.width(setting.display) + 12
                    else -> 0
                }
                font.width(setting.name) + control > row - 18
            }.map { "${module.name}: ${it.name}" } + listOfNotNull(module.name.takeIf { font.width("§l$it") > row - ModuleMenuScreen.CONTROLS - 12 })
        } + screen.tabs.map { it.title }.filter { font.width(it) > 95 }
    }

    /** [sent] without the traffic that never stops. */
    private fun actions(sent: Map<Pair<String, String?>, Int>) = sent.filterKeys { it.second != null || it !in baseline }

    private fun table(title: String, sent: Map<Pair<String, String?>, Int>) {
        log("PACKETS: $title")
        for ((key, count) in sent.entries.sortedByDescending { it.value }) log("PACKETS:   $count x ${key.first} from ${key.second ?: "Minecraft"}")
    }
}
