package com.skyfart.dev

import com.google.gson.Gson
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.config.ModuleConfig
import com.skyfart.dev.SelfTest.check
import com.skyfart.dev.SelfTest.fakeChest
import com.skyfart.dev.SelfTest.screenshot
import com.skyfart.dev.SelfTest.serverCommand
import com.skyfart.features.Addon
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.dungeon.boss.WitherDragons
import com.skyfart.features.impl.hud.MaskTimers
import com.skyfart.features.impl.hud.QuiverDisplay
import com.skyfart.features.impl.inventory.ContainerValue
import com.skyfart.features.impl.inventory.ProfileViewer
import com.skyfart.features.impl.kuudra.Vesuvius
import com.skyfart.features.impl.misc.MiningFixes
import com.skyfart.features.impl.misc.Tweaks
import com.skyfart.features.impl.render.CameraUtils
import com.skyfart.features.impl.render.CleanView
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.features.impl.render.ClickGUIScreen
import com.skyfart.utils.handlers.ServerTick
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.skyblock.SackContents
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.gui.screens.LevelLoadingScreen
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.IronBarsBlock
import org.lwjgl.openal.AL10
import java.io.File
import kotlin.math.abs

/**
 * `SKYFART_SELFTEST=features` (two minutes): the menus and commands, settings carried over from merged modules, and the
 * smaller features that need a world: sacks, timers, quiver, lava, gemstones, the loading screen. Then the part of each [Addon].
 */
internal object FeatureSelfTest {

    private class Step(val delay: Int, val run: () -> Unit)

    private val steps = ArrayList<Step>()
    private var index = 0
    private var waited = 0
    private var loadingScreens = 0

    fun step(): Boolean {
        if (steps.isEmpty()) plan()
        mc.gui.toastManager().clear()
        if (mc.gui.screen() is LevelLoadingScreen) loadingScreens++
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

    private fun Module.on(on: Boolean = true) {
        if (switchedOn != on) toggle()
    }

    private fun Module.switch(name: String) = settings.getValue(name) as BooleanSetting

    private fun command(line: String) {
        @Suppress("UNCHECKED_CAST")
        ClientCommands.getActiveDispatcher()!!.execute(line, mc.connection!!.suggestionsProvider as FabricClientCommandSource)
    }

    private fun item(item: Item, name: String, vararg lore: String) = ItemStack(item).apply {
        set(DataComponents.CUSTOM_NAME, Component.literal(name))
        set(DataComponents.LORE, ItemLore(lore.map { Component.literal(it) }))
    }

    private fun plan() {
        after(40) {
            serverCommand("gamemode creative @p")
            serverCommand("gamerule spawn_mobs false")
            SkyBlockLocation.forced = true
            environment()
            menus()
        }
        for (name in listOf("gui", "ui", "terminals", "simulator")) {
            after(5) { command("sf $name") }
            after(15) {
                val screen = mc.gui.screen()
                check("/sf $name opens its menu", if (name.endsWith("ui")) screen === ClickGUIScreen else (screen as? MockScreen)?.mock == MockMenus.Mock.SIMULATOR)
                screenshot("sf $name")
                mc.gui.setScreen(null)
            }
        }
        configs()
        sacks()
        huds()
        lava()
        gemstones()
        loading()
        for (addon in Addon.all) for (part in addon.selfTest) after(10) { part(::check) }
        after(5) {
            SkyBlockLocation.forced = false
            mc.gui.setScreen(null)
        }
    }

    /** The self-test must not get in the way of whoever uses the computer. */
    private fun environment() {
        check("the game thinks it has the mouse (or is in the background)", mc.mouseHandler.isMouseGrabbed || !mc.isWindowActive)
        //? if >=26.3 {
        check("the real cursor is free", !org.lwjgl.sdl.SDLMouse.SDL_GetWindowRelativeMouseMode(mc.window.handle()))
        //?} else {
        /*check("the real cursor is free", org.lwjgl.glfw.GLFW.glfwGetInputMode(mc.window.handle(), org.lwjgl.glfw.GLFW.GLFW_CURSOR) == org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL)
        *///?}
        check("the sound output is muted (${AL10.alGetListenerf(AL10.AL_GAIN)})", AL10.alGetListenerf(AL10.AL_GAIN) == 0f)
    }

    private fun menus() {
        check("Click GUI and Profile Viewer have no block", !ClickGUIModule.inClickGui && !ProfileViewer.inClickGui)
        val gone = listOf("Tweaker", "Reconnect", "Borderless Fullscreen", "Mute Game Audio on Alt Tab", "Hide Hunger", "Drill Fix").filter { it.lowercase() in ModuleManager.modules }
        check("merged modules are gone: $gone", gone.isEmpty())
        val mode = WitherDragons.settings.getValue("Priority Mode") as SelectorSetting<*>
        val order = WitherDragons.settings.getValue("Priority Order") as RenderableSetting<*>
        val open = WitherDragons.settings.getValue(WitherDragons.PRIORITY) as com.skyfart.clickgui.settings.impl.DropdownSetting
        open.value = true
        mode.reset()
        val shown = (0..2).associate { mode.value.name to order.isVisible.also { mode.cycle() } }
        check("the dragon list is only there for My Order, and Standard is the default: $shown", shown == mapOf("STANDARD" to false, "FIRST_SPAWNED" to false, "MY_ORDER" to true))
        mode.reset()
        open.value = false

        val level = Vesuvius.settings.getValue("Kuudra Pet Level")
        val rarity = Vesuvius.settings.getValue("Kuudra Pet Rarity") as SelectorSetting<*>
        val none = Vesuvius.petBonus()
        (level as com.skyfart.clickgui.settings.Saving).read(com.google.gson.JsonPrimitive(100), Gson())
        val legendary = Vesuvius.petBonus()
        rarity.cycle()
        val rare = Vesuvius.petBonus()
        level.reset()
        rarity.reset()
        check("Kuudra pet: $none% without, $legendary% at Legendary 100, $rare% at Rare 100", none == 0.0 && abs(legendary - 20) < 1e-6 && abs(rare - 15) < 1e-6)
    }

    private fun configs() {
        val file = File(mc.gameDirectory, "config/skyfart/selftest-config.json")
        after(5) {
            file.writeText(
                """[{"name":"Tweaks","enabled":false,"settings":{"Hide Recipe Book":true,"From Elsewhere":7}},{"name":"Reconnect","enabled":true,"settings":{}},
                {"name":"Clean View","enabled":false,"settings":{"Hide Lightning":true}},{"name":"Hide Hunger","enabled":true,"settings":{"SkyBlock Only":false}},
                {"name":"Drill Fix","enabled":true,"settings":{"All Items":true}},{"name":"Only in Another Edition","enabled":true,"settings":{"x":1}}]"""
            )
            val config = ModuleConfig(file)
            for (module in listOf(Tweaks, CleanView, MiningFixes)) config.modules[module.name.lowercase()] = module
            config.load()
            check("Reconnect moved into Tweaks, with nothing else turned on", Tweaks.switchedOn && Tweaks.switch("Reconnect").value && !Tweaks.switch("Hide Recipe Book").value)
            check("Hide Hunger moved into Clean View, with nothing else turned on",
                CleanView.switchedOn && CleanView.switch("Hide Hunger").value && !CleanView.switch("Hunger: SkyBlock Only").value && !CleanView.switch("Hide Lightning").value)
            check("Drill Fix moved into Mining Fixes", MiningFixes.switchedOn && MiningFixes.switch("Drill Fix").value && MiningFixes.switch("All Items").value)
            config.save()
        }
        after(20) {
            val text = file.readText()
            check("what another edition saved is kept", "Only in Another Edition" in text && "From Elsewhere" in text && "\"Reconnect\",\n    \"enabled\"" !in text)
            for (module in listOf(Tweaks, CleanView, MiningFixes)) module.settings.values.forEach { it.reset() }

            file.writeText(
                """[{"name":"Camera Utils","enabled":true,"settings":{"Remove Fire Overlay":false,"Remove Loading Screen":true}},
                {"name":"Tweaker","enabled":true,"settings":{"Reconnect":false,"Hide Held Item Name":true}},
                {"name":"Mute Game Audio on Alt Tab","enabled":true,"settings":{"Background Volume":20}},{"name":"Borderless Fullscreen","enabled":false,"settings":{}}]"""
            )
            val config = ModuleConfig(file)
            for (module in listOf(CameraUtils, Tweaks)) config.modules[module.name.lowercase()] = module
            config.load()
            val on = Tweaks.settings.values.filterIsInstance<BooleanSetting>().filter { it.value }.map { it.name }
            check("Tweaks keeps what was on: $on", Tweaks.switchedOn && on.toSet() == setOf("Remove Loading Screen", "Mute Game Audio on Alt Tab", "Hide Held Item Name"))
            check("Tweaks keeps the background volume, Camera Utils its own settings",
                (Tweaks.settings.getValue("Background Volume") as com.skyfart.clickgui.settings.impl.NumberSetting<*>).value == 20 && !CameraUtils.switch("Remove Fire Overlay").value)
            config.save()
        }
        after(20) {
            val text = file.readText()
            check("the old entries are gone after saving", text.split("Remove Loading Screen").size == 2 && "Tweaker" !in text)
            file.delete()
            for (module in listOf(Tweaks, CameraUtils)) module.settings.values.forEach { it.reset() }
        }
    }

    private fun sacks() {
        after(5) {
            PriceService.setPrices(bazaar = mapOf("COBBLESTONE" to 2.0, "ROUGH_RUBY_GEM" to 3.0, "FINE_RUBY_GEM" to 1000.0), lowestBin = emptyMap())
            ContainerValue.on()
            check("sack numbers", SackContents.number("1,234") == 1234L && SackContents.number("20.2k") == 20200L)
            val stone = item(Items.COBBLESTONE, "§aCobblestone", "§8Item Sack", "", "§7Stored: §e1,500§7/60.5k").apply {
                set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(net.minecraft.nbt.CompoundTag().apply { putString("id", "COBBLESTONE") }))
            }
            mc.setScreenAndShow(fakeChest("Large Mining Sack", 3, mapOf(
                10 to stone,
                11 to item(Items.PLAYER_HEAD, "§cRuby Gemstones", "§fRough: §e2,000 §7(2,000)", "§aFlawed: §e0", "§9Fine: §e3"),
                12 to item(Items.STONE, "§aStone", "§7Stored: §70§7/60.5k"),
                22 to item(Items.BARRIER, "§cClose"),
            )))
        }
        after(10) {
            check("sack total is 12,000 (${ContainerValue.lastShownTotal})", ContainerValue.lastShownTotal == 12_000.0)
            screenshot("sack value")
            check("not a sack: Sack of Sacks, Chest", !SackContents.isSack(fakeChest("Sack of Sacks", 3, emptyMap())) && !SackContents.isSack(fakeChest("Chest", 3, emptyMap())))
            mc.gui.setScreen(null)
            ContainerValue.on(false)
        }
    }

    private fun huds() {
        after(5) {
            MaskTimers.on()
            QuiverDisplay.on()
            CleanView.on()
            serverCommand("tellraw @a \"§aSecond Wind Activated! §r§aYour Spirit Mask saved your life!\"")
            serverCommand("tellraw @a \"§aYour §r§9⚚ Bonzo's Mask §r§asaved your life!\"")
            // Without a picked location, a singleplayer world counts as a dungeon, where the quiver is below the map's slot.
            SelfTest.serverSet(mc.player!!.inventory.selectedSlot, item(Items.BOW, "§aBow"))
            SelfTest.serverSet(9, item(Items.ARROW, "§fFlint Arrow", "§7Active Arrow: §fFlint Arrow", "§7Arrows Remaining: §a1,337"))
        }
        after(20) {
            val (spirit, bonzo, phoenix) = MaskTimers.Saver.entries
            // Hypixel sends a ping every tick, a singleplayer world does not.
            repeat(30) { ServerTick.tick() }
            check("mask timers: Spirit ${spirit.cooldown}, Bonzo ${bonzo.cooldown}, Phoenix ${phoenix.cooldown}", spirit.cooldown == 570 && bonzo.cooldown == 3570 && phoenix.cooldown == 0)
            check("mask timers: active first (${spirit.active})", spirit.active == 30)
            check("quiver: ${QuiverDisplay.quiver?.count} ${QuiverDisplay.quiver?.name}", QuiverDisplay.quiver?.count == 1337)
            check("quiver: shown with a bow in hand", QuiverDisplay.shown)
            screenshot("mask timers and quiver")
            SelfTest.serverSet(mc.player!!.inventory.selectedSlot, ItemStack.EMPTY)
            DevTools.picked = DevTools.Location.GARDEN
            SelfTest.serverSet(8, item(Items.FEATHER, "§fArrow", "§7Arrows Remaining: §a12"))
        }
        after(20) {
            check("quiver outside dungeons: ${QuiverDisplay.quiver?.count}", QuiverDisplay.quiver?.count == 12)
            check("quiver: hidden without a bow", !QuiverDisplay.shown)
            check("mask timers start over in another lobby", MaskTimers.Saver.entries.all { it.cooldown == 0 })
            screenshot("low on arrows")
            val flint = item(Items.ARROW, "§fFlint Arrow", "§f§lCOMMON ARROW").copyWithCount(64)
            val menu = fakeChest("Quiver", 3, mapOf(0 to flint, 1 to flint, 2 to item(Items.ARROW, "§aArrow", "§a§lUNCOMMON ARROW").copyWithCount(30), 22 to item(Items.BARRIER, "§cClose")))
            QuiverDisplay.readMenu(menu)
            check("quiver menu: the type in use is counted (${QuiverDisplay.quiver?.name} ${QuiverDisplay.quiver?.count})", QuiverDisplay.quiver?.count == 30)
            com.skyfart.events.MessageEvent.Chat("You set your selected arrow type to Flint Arrow!", Component.literal("You set your selected arrow type to Flint Arrow!")).postAndCatch()
            check("quiver menu: another type picked (${QuiverDisplay.quiver?.name} ${QuiverDisplay.quiver?.count})", QuiverDisplay.quiver?.count == 128)
            menu.menu.slots[1].set(ItemStack.EMPTY)
            QuiverDisplay.readMenu(menu)
            check("quiver menu: a stack taken out", QuiverDisplay.quiver?.count == 64)
            DevTools.picked = DevTools.Location.REAL
            MaskTimers.on(false)
            QuiverDisplay.on(false)
        }
    }

    private fun lava() {
        var before = 0
        after(5) {
            CameraUtils.on()
            before = CameraUtils.hiddenLava
            serverCommand("execute at @p run fill ~-1 ~ ~-1 ~1 ~2 ~1 lava")
        }
        after(30) {
            check("inside lava without its fog", CameraUtils.hiddenLava > before && mc.player!!.isInLava)
            screenshot("inside lava")
            serverCommand("execute at @p run fill ~-8 ~-4 ~-8 ~8 ~4 ~8 air replace lava")
        }
    }

    private fun gemstones() {
        val glass = Blocks.STAINED_GLASS_PANE.pick(DyeColor.RED)
        for (fix in listOf(false, true)) {
            val spot = { BlockPos.containing(mc.player!!.position()).above(6) }
            var pos = BlockPos.ZERO
            after(5) {
                MiningFixes.on(fix)
                pos = spot()
                val level = mc.level!!
                // Only on the client, like a server that does not say more than it has to.
                level.setBlock(pos, glass.defaultBlockState().setValue(IronBarsBlock.WEST, true), 18)
                level.setBlock(pos.west(), glass.defaultBlockState().setValue(IronBarsBlock.EAST, true), 18)
            }
            after(3) { mc.level!!.setServerVerifiedBlockState(pos, Blocks.AIR.defaultBlockState(), 19) }
            after(3) {
                val connected = mc.level!!.getBlockState(pos.west()).getValue(IronBarsBlock.EAST)
                check("gemstone fix ${if (fix) "on: the pane lets go" else "off: the pane keeps its shape"}", connected != fix)
                mc.level!!.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 18)
            }
        }
    }

    private fun loading() {
        val loaded = ArrayList<Int>()
        for ((skip, world) in listOf(false to "the_nether", true to "overworld")) {
            after(10) {
                Tweaks.on()
                Tweaks.switch("Remove Loading Screen").value = skip
                loadingScreens = 0
                PacketMonitor.startRecording()
                serverCommand("execute in minecraft:$world run tp @p 0 120 0")
            }
            after(120) {
                val packets = PacketMonitor.stopRecording()
                loaded += packets.filterKeys { it.first == "PlayerLoaded" }.values.sum()
                check("loading screen ${if (skip) "skipped" else "shown"} on the way to $world ($loadingScreens ticks)", (loadingScreens == 0) == skip && mc.player!!.connection.hasClientLoaded() && mc.gui.screen() == null)
            }
        }
        after(1) {
            check("the server is told once that the player is loaded, with and without the screen: $loaded", loaded == listOf(1, 1))
            Tweaks.switch("Remove Loading Screen").reset()
        }
    }
}
