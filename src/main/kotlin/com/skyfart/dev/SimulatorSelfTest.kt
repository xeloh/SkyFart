package com.skyfart.dev

import com.google.gson.JsonParser
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.ChangelogScreen
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.MapSetting
import com.skyfart.dev.SelfTest.check
import com.skyfart.dev.SelfTest.log
import com.skyfart.dev.SelfTest.screenshot
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.dungeon.DungeonScreen
import com.skyfart.features.impl.dungeon.LeapMenu
import com.skyfart.features.impl.dungeon.boss.ArrowAlign
import com.skyfart.features.impl.dungeon.boss.ArrowsDevice
import com.skyfart.features.impl.dungeon.boss.SimonSays
import com.skyfart.features.impl.kuudra.ChestCap
import com.skyfart.features.impl.kuudra.KuudraAlerts
import com.skyfart.features.impl.kuudra.KuudraScreen
import com.skyfart.features.impl.kuudra.KuudraSplits
import com.skyfart.features.impl.kuudra.KuudraTracker
import com.skyfart.features.impl.kuudra.Vesuvius
import com.skyfart.features.impl.misc.DisconnectScreen
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.utils.UpdateChecker
import com.skyfart.utils.itemId
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.skyblock.SplitsManager
import com.skyfart.utils.skyblock.Supply
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.DungeonUtils
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.nbt.ByteArrayTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.NbtIo
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import java.io.File

/**
 * `SKYFART_SELFTEST=simulator`, in a fresh singleplayer world: the Master Switch (and what it saves), the update notice
 * and changelog, what *Use Salvaged* applies to, schematic files, then every run of the [Simulator] phase by phase with
 * every Dungeons and Kuudra module on, every test alert and every test item, and that stopping puts everything back.
 */
internal object SimulatorSelfTest {

    /** Runs when [ready], or fails after [timeout] ticks. */
    private class Step(val delay: Int, val timeout: Int, val name: String, val ready: () -> Boolean, val run: () -> Unit)

    private val steps = ArrayList<Step>()
    private var index = 0
    private var waited = 0

    /** Titles since the last [forget]. */
    private val titles = LinkedHashSet<String>()
    private var lastTitle: Any? = null

    fun step(): Boolean {
        if (steps.isEmpty()) plan()
        mc.gui.toastManager().clear()
        title()?.takeIf { it !== lastTitle }?.let { titles += it.string.replace(Regex("§."), "") }
        lastTitle = title()
        val next = steps.getOrNull(index) ?: return true
        if (waited++ < next.delay) return false
        if (!next.ready()) {
            if (waited < next.delay + next.timeout) return false
            check("${next.name} (waited ${next.timeout} ticks)", false)
        }
        waited = 0
        index++
        next.run()
        return false
    }

    private val titleField by lazy { mc.gui.hud.javaClass.getDeclaredField("title").apply { isAccessible = true } }
    private fun title() = titleField.get(mc.gui.hud) as Component?

    private fun after(ticks: Int, run: () -> Unit) {
        steps += Step(ticks, 0, "", { true }, run)
    }

    private fun whenever(name: String, timeout: Int = 1200, ready: () -> Boolean, run: () -> Unit = {}) {
        steps += Step(2, timeout, name, ready, run)
    }

    private fun chat() = (mc.gui.hud.chat as ChatComponentAccessor).skyfartAllMessages.map { it.content().string.replace(Regex("§."), "") }

    private fun forget() {
        titles.clear()
        mc.gui.hud.chat.clearMessages(false)
    }

    private val modules: List<Module> get() = ModuleManager.modules.values.filter { it.category == Category.DUNGEONS || it.category == Category.KUUDRA }
    private val configFile = File(SkyFart.configDir, "skyfart-config.json")
    private var home = Vec3.ZERO

    private fun plan() {
        val pauses = mc.options.pauseOnLostFocus
        after(40) {
            mc.options.pauseOnLostFocus = false
            DevTools.picked = DevTools.Location.REAL
            PacketMonitor.restore(log = false, logVanilla = false, mask = false)
        }
        if (System.getenv("SKYFART_SELFTEST") == "devices") {
            after(5) {
                for (module in listOf(SimonSays, ArrowAlign, ArrowsDevice)) if (!module.enabled) module.toggle()
                home = mc.player!!.position()
            }
            devices()
            after(5) { Simulator.stop() }
            cleanedUp()
            return after(20) { mc.options.pauseOnLostFocus = pauses }
        }
        masterSwitch()
        updates()
        screens()
        salvage()
        schematics()
        simulator()
        alerts()
        items()
        schematicRun()
        after(20) { mc.options.pauseOnLostFocus = pauses }
    }

    // --- Master Switch

    private fun masterSwitch() {
        for ((screen, category) in listOf(DungeonScreen to Category.DUNGEONS, KuudraScreen to Category.KUUDRA)) {
            val name = category.name
            var on = emptyList<Module>()
            after(5) {
                // Every third module on.
                screen.modules.forEachIndexed { index, module -> if (module.switchedOn != (index % 3 == 0)) module.toggle() }
                on = screen.modules.filter { it.enabled }
                screen.master = false
                check("$name Master Switch off: none of ${screen.modules.size} modules runs, ${on.size} stay switched on", on.size > 3 && screen.modules.none { it.enabled } && screen.modules.filter { it.switchedOn } == on)
                val other = ModuleManager.modules.values.filter { it.category != category && it.switchedOn }
                check("$name Master Switch off: the rest of SkyFart still runs (${other.size})", other.isNotEmpty() && other.all { it.enabled })
                screen.open()
            }
            after(15) { screenshot("$name: Master Switch off") }
            after(20) {
                mc.gui.setScreen(null)
                // What a restart reads.
                val saved = JsonParser.parseString(configFile.readText()).asJsonArray.map { it.asJsonObject }
                val savedOn = saved.filter { it["enabled"].asBoolean }.map { it["name"].asString }.toSet()
                check("$name Master Switch off: the file keeps every module's own switch", screen.modules.all { (it.name in savedOn) == it.switchedOn })
                category.paused = false
                ClickGUIModule.config?.load()
                ClickGUIModule.loadPausedMenus()
                check("$name Master Switch: still off after loading the file", category.paused && screen.modules.none { it.enabled } && screen.modules.filter { it.switchedOn } == on)
                // One module is switched while everything is off.
                val extra = screen.modules.first { !it.switchedOn }
                extra.toggle()
                check("$name Master Switch off: switching ${extra.name} on does not start it", extra.switchedOn && !extra.enabled)
                extra.toggle()
                screen.master = true
                check("$name Master Switch on: the same modules run again", screen.modules.filter { it.enabled } == on)
            }
        }
    }

    // --- update notice and the changed screens

    private const val NOTES = "## Added\n- **Simulators** for `F7` and *Kuudra*\n  - with a [link](https://example.com)\n- A long line that has to be wrapped because it does not fit into the width of the changelog screen at all, not even nearly\n\n## Fixed\nNothing.\n"

    private fun updates() {
        val release = UpdateChecker.Release("v9.9.9", "https://github.com/xeloh/SkyFart/releases/tag/v9.9.9", NOTES + (1..40).joinToString("\n") { "- Line $it" })
        after(5) {
            forget()
            UpdateChecker.latest = release
            val lines = UpdateChecker.notice(release)
            lines.forEach { modMessage(it) }
            check("update notice: ${chat().reversed()}", chat().reversed() == listOf(
                "[SkyFart] SkyFart found a new update: 9.9.9.", "[SkyFart] CLICK HERE to open the download page.", "[SkyFart] CLICK HERE to view changes in-game.",
            ))
            val clicks = lines.map { line -> line.toFlatList().firstNotNullOfOrNull { it.style.clickEvent } }
            check("update notice: what its clicks do", clicks[0] == null && (clicks[1] as? ClickEvent.OpenUrl)?.uri.toString() == release.url && (clicks[2] as? ClickEvent.RunCommand)?.command() == "/sf changelog")
            PacketMonitor.startRecording()
            // What a click on a command in chat does.
            mc.player!!.connection.sendUnattendedCommand("sf changelog", null)
        }
        after(10) {
            val sent = PacketMonitor.stopRecording().filterKeys { "Command" in it.first || "Chat" in it.first }
            check("the changelog opens from chat, and no command is sent: $sent", mc.gui.screen() === ChangelogScreen && sent.isEmpty())
            screenshot("changelog")
            mc.gui.screen()?.onClose()
            UpdateChecker.latest = null
        }
    }

    private fun screens() {
        after(5) { DevScreen.open() }
        after(15) {
            check("/sf dev is open", mc.gui.screen() === DevScreen)
            screenshot("developer tools")
            mc.gui.setScreen(DisconnectScreen(PauseScreen(true), {}) {})
        }
        after(10) {
            check("the disconnect dialog is open", mc.gui.screen() is DisconnectScreen)
            screenshot("disconnect dialog")
            mc.gui.setScreen(null)
            check("Leap Menu has a background color and no Color Style", "Color Style" !in LeapMenu.settings && "Background Color" in LeapMenu.settings)
            check("Kuudra Splits has no Current Split HUD", "Current Split HUD" !in KuudraSplits.settings && "Show Empty Splits" in KuudraSplits.settings)
        }
    }

    // --- Use Salvaged

    private fun salvage() = after(5) {
        PriceService.setPrices(mapOf("ESSENCE_CRIMSON" to 1000.0), emptyMap())
        fun value(name: String) = Vesuvius.parseItemValue(Component.literal(name), salvage = true) ?: 0.0
        val pieces = listOf("Crimson", "Terror", "Aurora", "Fervor").flatMap { set -> listOf("Helmet", "Chestplate", "Leggings", "Boots").map { "$set $it" } } + listOf("Aurora Staff", "Hollow Wand")
        val molten = listOf("Molten Necklace", "Molten Cloak", "Molten Belt", "Molten Bracelet")
        val worthless = (pieces + molten).filter { value(it) <= 0 }
        check("Use Salvaged values all ${pieces.size + molten.size} items (not: $worthless)", worthless.isEmpty())
        val others = listOf("Hollow Helmet", "Hollow Boots", "Moltenfish Shard", "Magma Lord Boots", "Glacite Helmet", "Shadow Assassin Cloak", "Molten Powder", "Wheel of Fate").filter { value(it) > 0 }
        check("Use Salvaged values nothing else (but: $others)", others.isEmpty())
        check("Use Salvaged off changes nothing", (pieces + molten).none { (Vesuvius.parseItemValue(Component.literal(it), salvage = false) ?: 0.0) > 0 })
        check("more stars are worth more", value("Crimson Helmet ✪✪✪") > value("Crimson Helmet"))
        for (module in listOf(Vesuvius, KuudraTracker)) {
            val description = module.settings["Use Salvaged"]?.description.orEmpty()
            check("${module.name} has Use Salvaged and says what it applies to", listOf("Crimson", "Terror", "Aurora", "Fervor", "Aurora Staff", "Hollow Wand", "Molten Equipment").all { it in description })
        }
    }

    // --- schematic files

    private fun schematics() = after(5) {
        val folder = Schematics.folder
        val nether = Blocks.NETHER_BRICKS
        writeLitematic(File(folder, "Kuudra T5@10,60,-20.litematic"))
        val blueprint = Schematics.read(checkNotNull(Schematics.find(listOf("t5", "kuudra"))), BlockPos.ZERO)
        val region = blueprint.regions.single()
        fun at(x: Int, y: Int, z: Int): BlockState = region.palette[region.states[(y * region.length + z) * region.width + x]]
        check("a .litematic is read at its corner, across packed longs", region.x == 10 && region.y == 60 && region.z == -20 && region.states.size == 5 * 4 * 6 &&
            (0 until 120).all { region.states[it] == it % 5 } && at(1, 0, 0).block == nether && at(2, 0, 0).getValue(BlockStateProperties.AXIS).name == "X" && at(4, 0, 0).block == Blocks.SEA_LANTERN)

        val old = CompoundTag().apply {
            putShort("Width", 2)
            putShort("Height", 1)
            putShort("Length", 2)
            put("Blocks", ByteArrayTag(byteArrayOf(1, 5, 112, 0)))
            put("Data", ByteArrayTag(byteArrayOf(0, 2, 0, 0)))
        }
        val file = File(folder, "old m6.schematic")
        NbtIo.writeCompressed(old, file.toPath())
        val legacy = Schematics.read(checkNotNull(Schematics.find(listOf("m6"))), BlockPos(0, 70, 0)).regions.single()
        check("a .schematic is read in the middle", legacy.x == -1 && legacy.y == 70 && legacy.states.map { legacy.palette[it].block } == listOf(Blocks.STONE, Blocks.BIRCH_PLANKS, nether, Blocks.AIR))

        val broken = File(folder, "f4.litematic").apply { writeText("not a schematic") }
        check("a broken file is refused", runCatching { Schematics.read(broken, BlockPos.ZERO) }.isFailure)
        // F4 falls back to the flat floors with this file; the others are for later.
        folder.listFiles().orEmpty().filter { it != broken }.forEach { it.delete() }
    }

    /** 5 x 4 x 6 blocks in turn from a palette of 5, saved by 1.21.4, with a negative size. */
    private fun writeLitematic(file: File) {
        val palette = ListTag()
        fun add(name: String, vararg properties: Pair<String, String>) {
            palette.add(CompoundTag().apply {
                putString("Name", "minecraft:$name")
                if (properties.isNotEmpty()) put("Properties", CompoundTag().apply { for ((key, value) in properties) putString(key, value) })
            })
        }
        add("air")
        add("nether_bricks")
        add("basalt", "axis" to "x")
        add("magma_block")
        add("sea_lantern")
        val count = 120
        val packed = LongArray((count * 3 + 63) / 64)
        for (index in 0 until count) for (bit in 0 until 3) if ((index % 5) shr bit and 1 == 1) (index * 3 + bit).let { packed[it / 64] = packed[it / 64] or (1L shl (it % 64)) }
        fun vector(x: Int, y: Int, z: Int) = CompoundTag().apply {
            putInt("x", x)
            putInt("y", y)
            putInt("z", z)
        }
        val root = CompoundTag().apply {
            putInt("MinecraftDataVersion", 4189)
            put("Regions", CompoundTag().apply {
                put("main", CompoundTag().apply {
                    put("Position", vector(3, 0, 0))
                    put("Size", vector(-5, 4, 6))
                    put("BlockStatePalette", palette)
                    put("BlockStates", LongArrayTag(packed))
                })
            })
        }
        NbtIo.writeCompressed(root, file.toPath())
    }

    // --- runs

    private var bests = emptyMap<String, String>()
    private var chestCount: Any? = null

    /** Everything that must not change in a pretended run: the personal bests and the chest count. */
    private fun records() = modules.flatMap { module -> module.settings.values.filter { it is MapSetting<*, *, *> }.map { "${module.name}/${it.name}" to it.value.toString() } }.toMap()

    private fun simulator() {
        after(5) {
            for (module in modules) {
                if (!module.switchedOn) module.toggle()
                for (setting in module.settings.values) when (setting) {
                    is BooleanSetting -> setting.value = true
                    is HUDSetting -> setting.value.enabled = true
                }
            }
            check("every Dungeons and Kuudra module runs (${modules.size})", modules.all { it.enabled })
            bests = records()
            chestCount = ChestCap.settings["Unopened Chests"]?.value
            home = mc.player!!.position()
        }
        after(5) {
            forget()
            Simulator.start(Simulator.Run.F7)
            check("the first start only warns", !Simulator.active && chat().any { "places blocks" in it })
        }
        for (run in Simulator.Run.entries - Simulator.Run.DEVICES) run(run)
        devices()
        after(5) {
            check("pretended runs changed no personal best", records() == bests)
            check("pretended runs left your chest count alone ($chestCount)", ChestCap.settings["Unopened Chests"]?.value == chestCount)
            Simulator.stop()
        }
        cleanedUp()
    }

    // --- practice devices

    private fun press(pos: BlockPos) {
        val player = Simulator.player
        player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(pos), Direction.WEST, pos, false))
    }

    /** Solves each device through the same clicks and arrows a player uses, and compares it with what its solver shows. */
    private fun devices() {
        fun doneIn(name: String) = whenever("devices: $name is done", ready = { chat().any { it.startsWith("[SkyFart] $name done in") } }) {
            check("devices: $name is done", true)
            forget()
            Simulator.next()
        }
        val simon = SimulatorDevices.SimonSays
        after(5) {
            forget()
            Simulator.start(Simulator.Run.DEVICES, sure = true)
        }
        whenever("devices: Simon Says is there", ready = { Simulator.run == Simulator.Run.DEVICES && Simulator.phaseName == "Simon Says" && mc.level!!.getBlockState(BlockPos(110, 121, 91)).block == Blocks.STONE_BUTTON })
        after(10) { Simulator.onServer { press(BlockPos(110, 121, 91)) } }
        for (round in 1..5) {
            whenever("devices: Simon Says round $round", ready = { simon.accepting && simon.round == round })
            after(14) {
                val expected = simon.sequence.map { it.east() }
                check("devices: Simon Says round $round is what the solver shows (${expected.size})", expected.size == round && SimonSays.clickInOrder.toList() == expected)
                if (round == 3) screenshot("devices: Simon Says")
                Simulator.onServer { simon.sequence.forEachIndexed { index, pos -> Simulator.later(1 + index * 3) { press(pos) } } }
            }
        }
        doneIn("Simon Says")
        whenever("devices: Arrow Align is there", ready = { Simulator.phaseName == "Arrow Align" && SimulatorDevices.Align.needed.isNotEmpty() })
        after(40) {
            // The solver follows server ticks, which only Hypixel and the simulator's pings count.
            check("devices: Arrow Align needs what the solver shows (${SimulatorDevices.Align.needed})", ArrowAlign.clicksRemaining.toMap() == SimulatorDevices.Align.needed)
            screenshot("devices: Arrow Align")
            Simulator.onServer { for (tick in 1..7) Simulator.later(tick * 2) { SimulatorDevices.Align.click() } }
        }
        doneIn("Arrow Align")
        val shot = LinkedHashSet<BlockPos>()
        for (block in 1..9) {
            whenever("devices: Sharp Shooter block $block", ready = { Simulator.phaseName == "Sharp Shooter" && SimulatorDevices.Shooter.lit.let { it != null && it !in shot && ArrowsDevice.targetPosition == it } }) {
                val target = SimulatorDevices.Shooter.lit!!
                shot += target
                if (block == 5) screenshot("devices: Sharp Shooter")
                Simulator.onServer { Simulator.summon("arrow", Vec3(target.x + 0.5, target.y + 0.5, 46.0), "Motion:[0.0,0.0,2.0],NoGravity:1b") }
            }
        }
        doneIn("Sharp Shooter")
        after(5) { check("devices: the solver marked nine different blocks", shot.size == 9) }
    }

    private fun cleanedUp() {
        whenever("the world is put back", ready = { !Simulator.active && !Arena.busy && Arena.changed == 0 })
        after(20) {
            val player = mc.player!!
            check("Stop: position, game mode and location are back (${player.position()})", player.position().distanceTo(home) < 3 && mc.gameMode?.playerMode == GameType.SURVIVAL && DevTools.location == DevTools.Location.REAL)
            check("Stop: no mob of the simulator is left", mc.level!!.entitiesForRendering().none { it.name.string.contains("Maxor") || it.name.string.contains("Spirit Bear") })
        }
    }

    private val names = ArrayList<String>()

    private fun run(run: Simulator.Run) {
        val label = "simulator ${run.label}"
        val phases = SimulatorRuns.of(run).phases
        after(5) {
            forget()
            names.clear()
            Simulator.start(run, sure = true)
        }
        for ((number, phase) in phases.withIndex()) {
            whenever("$label: ${phase.name} begins", ready = { Simulator.phaseName == phase.name }) { names += phase.name }
            after(if (phase.name in LONG) phase.seconds * 20 - 60 else 40) {
                inspect(run, phase.name, label)
                if (phase.name in SHOWN) screenshot("$label: ${phase.name}")
                if (phase.name !in LONG || number == phases.lastIndex) Simulator.next()
            }
        }
        after(15) {
            val rows = SplitsManager.currentRows()
            check("$label: went through $names", names == phases.map { it.name })
            check("$label: every split has a time: ${rows.map { "${it.name.drop(2)} ${it.time}" }}", rows.size > 3 && rows.all { it.time > 0 })
            check("$label: the tick timers run too (${rows.last().tickTime} ticks, ${rows.last().time} ms)", rows.last().let { it.tickTime * 50 in it.time * 8 / 10..it.time * 12 / 10 })
            check("$label: no split without a time is announced", chat().none { "E9s" in it })
            log("$label titles: $titles")
        }
    }

    /** Played to their end; the others are cut short. */
    private val LONG = setOf("Thorn", "Maxor", "Terminals", "Supplies", "Build", "Last Phase", "Dragons", "Relics")
    private val SHOWN = setOf("Thorn", "Giants", "Terminals", "Dragons", "Supplies", "Build", "Last Phase")

    private fun inspect(run: Simulator.Run, phase: String, label: String) {
        val kuudra = run == Simulator.Run.T5
        fun title(text: String) = check("$label: title \"$text\" in $phase", titles.any { text in it })
        when (phase) {
            "Clear" -> check("$label: floor, 47% cleared, the party: ${DungeonListener.dungeonTeammatesNoSelf.map { "${it.name} ${it.clazz}" }}", DungeonUtils.inClear &&
                DungeonUtils.floor == run.location.floor && DungeonListener.dungeonStats.percentCleared == 47 && DungeonListener.dungeonTeammatesNoSelf.size == 4)
            "Thorn" -> {
                title("Spirit Bow Dropped!")
                check("$label: the Spirit Bear is there", mc.level!!.players().any { it.name.string == "Spirit Bear" })
            }
            "Terracottas", "Giants" -> check("$label: in the boss room", DungeonUtils.inBoss)
            "Maxor" -> title("Crystals Placed!")
            "Terminals" -> check("$label: no terminal is left", mc.level!!.entitiesForRendering().none { it.name.string == "Inactive Terminal" })
            "Dragons" -> title("Red is spawning!")
            "Pre-Spot" -> check("$label: tier 5", kuudra && KuudraUtils.kuudraTier == 5)
            "Supplies" -> check("$label: phase 1, supplies taken", KuudraUtils.phase == 1 && Supply.entries.count { !it.isActive } == 6)
            "Build" -> {
                check("$label: phase 2, build at ${KuudraUtils.buildDonePercentage}%", KuudraUtils.phase == 2 && KuudraUtils.buildDonePercentage > 80)
                check("$label: Fresh Tools of you and a teammate", KuudraUtils.freshers.size == 2)
            }
            "DPS" -> title("Kuudra Stunned!")
            "Last Phase" -> {
                check("$label: phase 4, Kuudra at ${KuudraUtils.kuudraEntity?.health}", KuudraUtils.phase == 4 && (KuudraUtils.kuudraEntity?.health ?: 99_999f) < 10_000f)
                listOf("DPS!", "RIGHT!", "Dropship!", "JUMP!").forEach(::title)
            }
        }
    }

    // --- alerts and items

    private val expected = mapOf(
        TestAlerts.Alert.PRE_SPOT to "No Triangle!", TestAlerts.Alert.DROPSHIP to "Dropship!", TestAlerts.Alert.TENTACLE to "JUMP!", TestAlerts.Alert.CHEST_CAP to "Chest Cap Reached!",
        TestAlerts.Alert.MIMIC to "Mimic Killed!", TestAlerts.Alert.CRYSTALS to "Crystals Placed!", TestAlerts.Alert.MELODY to "SimArcher Melody 67%", TestAlerts.Alert.DRAGONS to "Red is your priority!",
        TestAlerts.Alert.RAGNAROCK to "Casted Rag",
    )
    private val expectedChat = mapOf(TestAlerts.Alert.FRESH to "FRESH! Build", TestAlerts.Alert.MANA_DRAIN to "Mana Drain: 1200 mana")

    private fun alerts() {
        // From the player's own place, each with its own switch of location if it needs one.
        for (alert in TestAlerts.Alert.entries) {
            after(5) {
                forget()
                TestAlerts.simulate(alert)
            }
            after(130) {
                expected[alert]?.let { title -> check("test alert ${alert.label}: title \"$title\" of $titles", titles.any { title in it }) }
                expectedChat[alert]?.let { line -> check("test alert ${alert.label}: \"$line\" in chat", chat().any { line in it }) }
            }
        }
        after(5) {
            check("test alerts left your chest count alone", ChestCap.settings["Unopened Chests"]?.value == chestCount)
            check("test alerts changed no personal best", records() == bests)
            forget()
            KuudraScreen.master = false
            TestAlerts.simulate(TestAlerts.Alert.DROPSHIP)
            check("a test alert says when the Master Switch is off", chat().any { "Master Switch" in it })
            KuudraScreen.master = true
            (KuudraAlerts.settings[KuudraAlerts.MANA_DRAIN] as BooleanSetting).value = false
            Simulator.stop()
        }
        cleanedUp()
    }

    private fun items() {
        for (item in TestItems.TestItem.entries) {
            after(3) { TestItems.give(item) }
            after(8) {
                val inventory = mc.player!!.inventory
                val stack = if (item.lastSlot) inventory.getItem(8) else inventory.selectedItem
                check("test item ${item.label} is ${stack.itemId}, in ${if (item.lastSlot) "the last slot" else "your hand"}", stack.itemId == item.skyBlockId)
            }
        }
        after(3) {
            forget()
            TestItems.give(TestItems.TestItem.RAGNAROCK)
        }
        after(8) { mc.gameMode!!.useItem(mc.player!!, InteractionHand.MAIN_HAND) }
        after(80) { check("a right-click on the Ragnarock test item casts it: $titles", "Casted Rag" in titles) }
        after(3) { TestItems.give(TestItems.TestItem.LEAP) }
        after(8) { mc.gameMode!!.useItem(mc.player!!, InteractionHand.MAIN_HAND) }
        after(8) {
            check("a right-click on the Infinileap test item opens the test Leap Menu", (mc.gui.screen() as? MockScreen)?.mock == MockMenus.Mock.LEAP)
            screenshot("Leap Menu")
            mc.gui.screen()?.onClose()
            MockMenus.open(MockMenus.Mock.CHEST)
        }
        after(10) {
            screenshot("Paid Chest")
            mc.gui.screen()?.onClose()
        }
    }

    /** A run on a map file. */
    private fun schematicRun() {
        after(5) {
            Schematics.folder.listFiles().orEmpty().forEach { it.delete() }
            writeLitematic(File(Schematics.folder, "kuudra@-60,90,-60.litematic"))
            Simulator.start(Simulator.Run.T5, sure = true)
        }
        whenever("T5 on a map file begins", ready = { Simulator.phaseName == "Pre-Spot" })
        after(20) {
            val level = mc.level!!
            check("the map file is in the world, with ground under you", level.getBlockState(BlockPos(-59, 90, -60)).block == Blocks.NETHER_BRICKS &&
                level.getBlockState(BlockPos(-56, 93, -55)).block == Blocks.SEA_LANTERN && mc.player!!.onGround())
            Simulator.stop()
        }
        cleanedUp()
        after(2) { Schematics.folder.listFiles().orEmpty().forEach { it.delete() } }
    }
}
