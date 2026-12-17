package com.skyfart.dev

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.chat.ChatTweaks
import com.skyfart.features.impl.hud.CooldownDisplay
import com.skyfart.features.impl.hud.CustomCrosshair
import com.skyfart.features.impl.hud.KickTimer
import com.skyfart.features.impl.hud.PerformanceHud
import com.skyfart.features.impl.inventory.ContainerHooks
import com.skyfart.features.impl.inventory.SlotBinding
import com.skyfart.features.impl.misc.AutoSprint
import com.skyfart.features.impl.render.HideHunger
import com.skyfart.features.impl.render.CameraUtils
import com.skyfart.features.impl.render.Fullbright
import com.skyfart.features.impl.render.HideWorldEffects
import com.skyfart.features.impl.render.CleanView
import com.skyfart.utils.ServerStats
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.InteractionHand
import net.minecraft.world.effect.MobEffects
import com.skyfart.features.impl.inventory.ContainerValue
import com.skyfart.features.impl.inventory.InventoryScale
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals
import com.skyfart.features.impl.inventory.ScrollableTooltips
import com.skyfart.features.impl.inventory.StorageCache
import com.skyfart.features.impl.inventory.StorageOverlay
import com.skyfart.features.impl.misc.Tweaker
import com.skyfart.features.impl.inventory.WardrobeKeybinds
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.mixin.MouseHandlerAccessor
import com.skyfart.utils.RomanNumerals
import com.skyfart.utils.skyblock.PriceService
import com.skyfart.utils.skyblock.SkyBlockItem
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.ChatFormatting
import net.minecraft.client.KeyMapping
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemLore
import org.spongepowered.asm.mixin.MixinEnvironment
import java.io.File
import java.util.Optional
import kotlin.math.ceil

/**
 * Development-only startup check, enabled with the environment variable `SKYFART_SELFTEST=1`
 * (only in a development environment, e.g. `gradlew :26.3:runClient`).
 *
 * 1. Title screen: audits every mixin (forces all targets to load, so a broken injector fails here),
 *    screenshots the ClickGUI and the HUD editor.
 * 2. Creates a fresh singleplayer world and checks the Batch 1 features there (Compact Chat, Copy Chat,
 *    Transparent Chat, Command Aliases, Inventory Scale, Container Background, Tweaker, Scrollable Tooltips),
 *    with screenshots of the chat and the inventory.
 * 3. Batch 2 in the same world: Roman numeral conversion (text, styled components, item tooltips), SkyBlock item
 *    data and price keys, Protect Item (drop key, throw in the inventory, trade/salvage/sell menus), Container
 *    Value with fixed prices, Storage Overlay page caching and drawing, Wardrobe Keybinds, with screenshots.
 *    Menus here are client-only chest screens with SkyBlock titles.
 * 4. Batch 2 live-test fixes: Roman numerals in component trees as Hypixel sends them, the Protect Item tooltip
 *    line and Slot Locking (drop and offhand keys, menu clicks, the Lock Key).
 * 5. Batch 3: kick timer from a chat message, custom crosshair, hidden hunger, fullbright at
 *    night, ability cooldown bar (use, refill, chat sync), TPS and ping, hidden explosion particles and lightning,
 *    nausea, fire and water overlays removed, Auto Sprint, with a screenshot of the HUD, then quits.
 *
 * With `SKYFART_SELFTEST=packets` only the mixin audit and [PacketSelfTest] run, with `terminals` only its terminals,
 * with `menus` only its menus, with `features` the [FeatureSelfTest],
 * with `simulator` the simulator of `/sf dev`, the Master Switch and the update notice ([SimulatorSelfTest]),
 * with `devices` only its practice devices.
 *
 * Every line is logged with the `[SkyFart SelfTest]` prefix; checks log `PASS` or `FAIL`.
 */
object SelfTest {

    private const val PREFIX = "[SkyFart SelfTest]"
    private const val COMPACT_TEXT = "SkyFart compact chat test"

    private enum class Phase { WAIT_TITLE, TITLE, WAIT_CREATE, WAIT_WORLD, WORLD, DONE }

    private var phase = Phase.WAIT_TITLE
    private var tick = 0
    private var failures = 0

    private val mode = System.getenv("SKYFART_SELFTEST")
    private val packetsOnly = mode in setOf("packets", "terminals", "menus", "simulator", "devices", "features")

    val enabled: Boolean
        get() = FabricLoader.getInstance().isDevelopmentEnvironment && (packetsOnly || mode == "1")

    fun init() {
        if (!enabled) return
        log("enabled")
        ClientTickEvents.END_CLIENT_TICK.register {
            runCatching(::step).onFailure {
                failures++
                SkyFart.logger.error("$PREFIX FAIL: exception in phase $phase at tick $tick", it)
                phase = Phase.DONE
                mc.stop()
            }
        }
    }

    private fun step() {
        when (phase) {
            Phase.WAIT_TITLE -> if (mc.gui.screen() is TitleScreen && mc.gui.overlay() == null) next(Phase.TITLE)
            Phase.TITLE -> titleStep()
            Phase.WAIT_CREATE -> if (mc.gui.screen() is CreateWorldScreen && tick++ == 20) {
                log("creating singleplayer world")
                CreateWorldScreen::class.java.getDeclaredMethod("onCreate").apply { isAccessible = true }.invoke(mc.gui.screen())
                next(Phase.WAIT_WORLD)
            }
            Phase.WAIT_WORLD -> if (mc.player != null && mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null) {
                log("world loaded")
                next(Phase.WORLD)
            }
            Phase.WORLD -> if (!packetsOnly) worldStep() else if (when (mode) {
                    "simulator", "devices" -> SimulatorSelfTest.step()
                    "features" -> FeatureSelfTest.step()
                    else -> PacketSelfTest.step()
                }
            ) finish()
            Phase.DONE -> Unit
        }
    }

    private fun titleStep() {
        when (tick++) {
            0 -> {
                log("title screen reached, auditing mixins")
                MixinEnvironment.getCurrentEnvironment().audit()
                log("mixin audit complete")
                if (packetsOnly) {
                    CreateWorldScreen.openFresh(mc) {}
                    return next(Phase.WAIT_CREATE)
                }
                for (name in listOf("fps display", "coordinates")) enable(ModuleManager.modules[name])
                mc.setScreenAndShow(SkyFart.clickGUI)
            }
            // Expand the FPS Display row of the HUD panel.
            25 -> clickUi(430, 62, InputConstants.MOUSE_BUTTON_RIGHT)
            50 -> screenshot("clickgui")
            60 -> mc.setScreenAndShow(HudManager)
            90 -> screenshot("hud editor")
            100 -> {
                CreateWorldScreen.openFresh(mc) {}
                next(Phase.WAIT_CREATE)
            }
        }
    }

    private fun worldStep() {
        val player = mc.player ?: return
        // Advancement and recipe toasts would cover the screenshots.
        mc.gui.toastManager().clear()
        when (tick++) {
            40 -> {
                listOf(ChatTweaks, CommandAliases, StorageOverlay, InventoryScale, ScrollableTooltips, Tweaker).forEach(::enable)
                setNumber(InventoryScale, "Scale", 0.75f)
                setNumber(StorageOverlay, "Opacity", 0)

                check("alias expands", CommandAliases.expand("dt") == "warp dungeon_hub")
                check("alias keeps arguments", CommandAliases.expand("dt now") == "warp dungeon_hub now")
                check("non-alias untouched", CommandAliases.expand("warp hub") == "warp hub")

                repeat(3) { mc.gui.hud.chat.addClientSystemMessage(Component.literal(COMPACT_TEXT)) }
                val messages = (mc.gui.hud.chat as ChatComponentAccessor).skyfartAllMessages
                check("compact chat keeps one copy", messages.count { it.content().string.startsWith(COMPACT_TEXT) } == 1)
                check("compact chat counter", messages.firstOrNull()?.content()?.string == "$COMPACT_TEXT (x3)")
            }
            45 -> mc.setScreenAndShow(ChatScreen("", false))
            55 -> {
                mc.keyboardHandler.clipboard = ""
                val screen = mc.gui.screen() ?: return
                val event = MouseButtonEvent(10.0, mc.window.guiScaledHeight - 44.0, MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0))
                screen.mouseClicked(event, false)
                check("copy chat copies clean text", mc.keyboardHandler.clipboard == COMPACT_TEXT)
            }
            60 -> screenshot("chat (compact + transparent)")
            65 -> {
                mc.gui.setScreen(null)
                player.inventory.setItem(0, ItemStack(Items.DIAMOND_SWORD))
                mc.setScreenAndShow(InventoryScreen(player))
            }
            75 -> {
                val screen = mc.gui.screen() as? InventoryScreen ?: return check("inventory screen open", false)
                check("inventory scale shrinks layout", screen.width == ceil(mc.window.guiScaledWidth / 0.75).toInt())
                check("tweaker hides recipe book", screen.children().none { it is ImageButton })
                val slot = screen.menu.slots.first { it.hasItem() }
                // Hover the slot (cursor in window pixels: GUI coordinates x inventory scale x window pixels per GUI unit) so the scrolled tooltip shows.
                val container = screen as AbstractContainerScreenAccessor
                val pixels = 0.75 * mc.window.screenWidth / mc.window.guiScaledWidth
                (mc.mouseHandler as MouseHandlerAccessor).apply {
                    setSkyfartXpos((container.skyfartLeftPos + slot.x + 8) * pixels)
                    setSkyfartYpos((container.skyfartTopPos + slot.y + 8) * pixels)
                }
            }
            78 -> {
                val screen = mc.gui.screen() as? InventoryScreen ?: return
                check("scrollable tooltips takes the wheel", ScrollableTooltips.onScroll(screen.menu.slots.first { it.hasItem() }, 0.0, -3.0))
            }
            80 -> {
                screenshot("inventory (scale 0.75, transparent background, scrolled tooltip)")
                ScrollableTooltips.reset()
            }
            90 -> {
                mc.gui.setScreen(null)
                InventoryScale.toggle()
                listOf(ReplaceRomanNumerals, ProtectItem, ContainerValue, StorageOverlay, WardrobeKeybinds).forEach(::enable)
                romanNumeralChecks()
                itemDataChecks()
                ProtectItem.uuids.remove(TEST_UUID)
                check("protect item toggles on", ProtectItem.toggle(gem) == true)
                check("protect item matches by uuid", ProtectItem.isProtected(gem.copy()) && !ProtectItem.isProtected(plain))
                blockedBefore = ProtectItem.blockedCount
                serverSet(0, gem)
            }
            // Drop key outside menus: blocked for the protected item, still works for another one.
            96 -> pressDrop()
            106 -> {
                check("protected item not dropped by the drop key", serverItem(0).count == gem.count)
                check("drop key block counted", ProtectItem.blockedCount > blockedBefore)
                serverSet(0, plain)
            }
            112 -> pressDrop()
            122 -> {
                check("unprotected item still drops", serverItem(0).isEmpty)
                serverSet(0, gem)
            }
            128 -> mc.setScreenAndShow(InventoryScreen(player))
            134 -> {
                val screen = mc.gui.screen() as? InventoryScreen ?: return check("inventory screen open", false)
                val slot = screen.menu.slots[36]
                check("protected item synced to client", ProtectItem.isProtected(slot.item))
                (screen as AbstractContainerScreenAccessor).skyfartSlotClicked(slot, slot.index, 0, ContainerInput.THROW)
            }
            144 -> {
                check("protected item not thrown from the inventory", serverItem(0).count == gem.count)
                menuBlockChecks()
                mc.gui.setScreen(null)
                PriceService.setPrices(
                    bazaar = mapOf("SKYFART_TEST_GEM" to 1000.0, "ENCHANTMENT_SHARPNESS_6" to 2_000_000.0),
                    lowestBin = mapOf("PET-ENDER_DRAGON-LEGENDARY" to 500_000_000.0),
                )
                mc.setScreenAndShow(fakeChest("Chest", 3, mapOf(0 to gem.copyWithCount(64), 1 to book, 2 to pet)))
            }
            156 -> {
                check("container value total (${ContainerValue.lastShownTotal})", ContainerValue.lastShownTotal == 502_064_000.0)
                check("container value only in storage menus",
                    ContainerValue.isStorageMenu(fakeChest("Ender Chest ✦ (2/9)", 3, emptyMap())) &&
                        ContainerValue.isStorageMenu(fakeChest("Jumbo Backpack (Slot #4)", 3, emptyMap())) &&
                        !ContainerValue.isStorageMenu(fakeChest("Auctions Browser", 3, emptyMap())))
                screenshot("container value")
            }
            160 -> mc.setScreenAndShow(fakeChest("Ender Chest (1/9)", 6, mapOf(9 to gem, 10 to book, 11 to pet, 20 to plain)))
            172 -> {
                check("ender chest page cached", StorageCache.pages[0]?.getOrNull(0)?.let(ProtectItem::isProtected) == true)
                mc.setScreenAndShow(fakeChest("Large Backpack (Slot #2)", 3, mapOf(9 to book, 26 to plain)))
            }
            184 -> {
                check("backpack page cached", StorageCache.pages[10]?.size == 18)
                mc.setScreenAndShow(fakeChest("Storage", 6, mapOf(
                    9 to ItemStack(Items.ENDER_CHEST), 10 to ItemStack(Items.DYE.gray()), 28 to ItemStack(Items.CHEST),
                )))
            }
            196 -> {
                val screen = mc.gui.screen() as? ContainerScreen
                check("storage overlay shown", screen != null && StorageOverlay.isShown(screen))
                check("storage overview pages known", 0 in StorageCache.known && 10 in StorageCache.known && 1 !in StorageCache.known)
                check("storage overlay draws cached pages (${StorageOverlay.lastDrawnPages})", StorageOverlay.lastDrawnPages >= 2)
                screenshot("storage overlay")
            }
            200 -> mc.gui.setScreen(null)
            215 -> {
                check("storage cache saved", File(SkyFart.configDir, "storage/${mc.user.profileId}.nbt").isFile)
                // The key a real press of "1" produces, as the screen key hook sees it.
                val one = InputConstants.getKey(KeyEvent(InputConstants.KEY_1, 0, 0))
                check("wardrobe keys inactive in other menus", !WardrobeKeybinds.onKey(fakeChest("Chest", 6, emptyMap()), one))
                val wardrobe = fakeChest("(1/2) Armor Sets", 6, mapOf(36 to ItemStack(Items.LEATHER_CHESTPLATE)))
                check("wardrobe key clicks its slot", WardrobeKeybinds.onKey(wardrobe, one) && WardrobeKeybinds.lastClickedSlot == 36)
                ProtectItem.uuids.remove(TEST_UUID)
                ProtectItem.save()
            }
            // --- Batch 2 live-test fixes
            225 -> {
                romanTreeChecks()
                check("protect item toggles on again", ProtectItem.toggle(gem) == true)
                val lines = gem.getTooltipLines(Item.TooltipContext.of(mc.level!!), mc.player, TooltipFlag.NORMAL)
                check("protect item tooltip line (${lines.lastOrNull()?.string})", lines.lastOrNull()?.string == "Protected by SkyFart")
                ProtectItem.toggle(gem)
                check("protect item tooltip line gone when unprotected", lines.size > 0 &&
                    gem.getTooltipLines(Item.TooltipContext.of(mc.level!!), mc.player, TooltipFlag.NORMAL).none { it.string == "Protected by SkyFart" })
                enable(SlotBinding)
                SlotBinding.locked.clear()
                SlotBinding.toggleLock(0)
                check("slot lock saved", File(SkyFart.configDir, "slot_binds.json").readText().contains("\"locked\""))
                player.inventory.setSelectedSlot(0)
                serverSet(0, plain)
                serverSet(Inventory.SLOT_OFFHAND, ItemStack.EMPTY)
            }
            231 -> pressDrop()
            233 -> KeyMapping.click(InputConstants.getKey(mc.options.keySwapOffhand.saveString()))
            241 -> {
                check("locked slot not dropped by the drop key", !serverItem(0).isEmpty)
                check("locked slot not swapped to the offhand", serverItem(Inventory.SLOT_OFFHAND).isEmpty && !serverItem(0).isEmpty)
                mc.setScreenAndShow(InventoryScreen(player))
            }
            249 -> {
                val screen = mc.gui.screen() as? InventoryScreen ?: return check("inventory screen open", false)
                val locked = screen.menu.slots[36]
                val free = screen.menu.slots[9]
                check("locked slot detected in menu", SlotBinding.isLocked(locked) && !SlotBinding.isLocked(free))
                check("lock blocks pickup", ContainerHooks.onSlotClicked(screen, locked, 36, 0, ContainerInput.PICKUP))
                check("lock blocks shift-click", ContainerHooks.onSlotClicked(screen, locked, 36, 0, ContainerInput.QUICK_MOVE))
                check("lock blocks number-key swap into it", ContainerHooks.onSlotClicked(screen, free, 9, 0, ContainerInput.SWAP))
                check("lock allows other slots", !ContainerHooks.onSlotClicked(screen, free, 9, 0, ContainerInput.PICKUP) &&
                    !ContainerHooks.onSlotClicked(screen, free, 9, 1, ContainerInput.SWAP))
                // Earlier steps can leave a test item on the cursor.
                screen.menu.setCarried(ItemStack.EMPTY)
                (screen as AbstractContainerScreenAccessor).skyfartSlotClicked(locked, 36, 0, ContainerInput.PICKUP)
                // The Lock Key over another slot locks it.
                (screen as AbstractContainerScreenAccessor).skyfartHoveredSlot = screen.menu.slots[37]
                SlotBinding.onKey(screen, InputConstants.getKey(KeyEvent(InputConstants.KEY_K, 0, 0)), null)
                check("lock key locks the hovered slot", 1 in SlotBinding.locked)
            }
            256 -> {
                check("locked item not picked up (carried ${player.containerMenu.carried}, server slot ${serverItem(0)}, client slot ${player.inventory.getItem(0)})",
                    player.containerMenu.carried.isEmpty && !serverItem(0).isEmpty)
                screenshot("inventory with locked slots")
            }
            262 -> {
                mc.gui.setScreen(null)
                SlotBinding.locked.clear()
                SlotBinding.toggleLock(0)
                SlotBinding.toggleLock(0)
                check("slots unlocked", SlotBinding.locked.isEmpty())
                serverSet(0, ItemStack.EMPTY)
            }

            // --- Batch 3
            270 -> {
                listOf(PerformanceHud, KickTimer, CooldownDisplay, CustomCrosshair, CameraUtils, CleanView, Fullbright, AutoSprint).forEach(::enable)
                (CleanView.settings["Hide Hunger"] as BooleanSetting).value = true
                PerformanceHud.settings.values.forEach { if (it is HUDSetting) it.value.enabled = true }
                SkyBlockLocation.forced = true
                serverCommand("tellraw @a \"§cYou were kicked while joining that server!\"")
                serverSet(1, wand)
                serverCommand("time set midnight")
            }
            278 -> {
                check("kick timer started (${KickTimer.format(KickTimer.endsAt - System.currentTimeMillis())})",
                    KickTimer.endsAt - System.currentTimeMillis() in 55_000L..60_000L)
                check("kick timer format", KickTimer.format(60_000) == "1:00" && KickTimer.format(500) == "0:01" && KickTimer.format(0) == "0:00")
                check("custom crosshair drawn", CustomCrosshair.drawnFrames > 0)
                check("hunger bar hidden", HideHunger.hiddenFrames > 0)
                check("fullbright applied", Fullbright.appliedFrames > 0)
                player.inventory.setSelectedSlot(1)
            }
            282 -> {
                val held = player.mainHandItem
                check("ability lore cooldown read", CooldownDisplay.cooldownOf(held) == 3.0)
                mc.gameMode!!.useItem(player, InteractionHand.MAIN_HAND)
                check("cooldown shows as durability bar", held.isBarVisible && held.barWidth < 13)
            }
            300 -> {
                val held = player.mainHandItem
                check("cooldown bar refills (${held.barWidth})", held.isBarVisible && held.barWidth in 1..12)
                screenshot("batch 3 hud (tps, ping, kick timer, crosshair, cooldown bar, no hunger, fullbright at night)")
                serverCommand("tellraw @a \"§cThis ability is on cooldown for 1s.\"")
            }
            304 -> check("chat sync shortens the cooldown", (CooldownDisplay.remaining(player.mainHandItem) ?: 1f) < 0.4f)
            330 -> {
                check("cooldown ends", !player.mainHandItem.isBarVisible)
                check("tps measured (${ServerStats.tps})", ServerStats.timeUpdates >= 2 && (ServerStats.tps ?: 0.0) in 10.0..20.0)
                check("ping measured (${ServerStats.measuredPing})", ServerStats.measuredPing != null)
                val explosionsBefore = HideWorldEffects.hiddenExplosions
                mc.level!!.addParticle(ParticleTypes.EXPLOSION, player.x, player.y + 1, player.z + 3, 0.0, 0.0, 0.0)
                mc.level!!.addParticle(ParticleTypes.EXPLOSION_EMITTER, player.x, player.y + 1, player.z + 3, 0.0, 0.0, 0.0)
                check("large explosion particles hidden", HideWorldEffects.hiddenExplosions == explosionsBefore + 2)
                serverCommand("execute as @p at @s run summon lightning_bolt ^ ^ ^6")
                serverCommand("effect give @p nausea 30 0 true")
            }
            345 -> {
                check("lightning bolt hidden", HideWorldEffects.hiddenLightning > 0)
                check("nausea on the player", player.hasEffect(MobEffects.NAUSEA))
                check("nausea removed", player.getEffectBlendFactor(MobEffects.NAUSEA, 1f) == 0f)
                CameraUtils.toggle()
                check("nausea back when off", player.getEffectBlendFactor(MobEffects.NAUSEA, 1f) > 0f)
                CameraUtils.toggle()
                serverCommand("effect clear @p")
                mc.singleplayerServer?.let { server -> server.execute { server.playerList.getPlayer(player.uuid)?.igniteForSeconds(3f) } }
                serverCommand("execute at @p run fill ~ ~ ~ ~ ~1 ~ water")
            }
            360 -> {
                check("fire overlay hidden", CameraUtils.hiddenFire > 0)
                check("water overlay hidden", CameraUtils.hiddenWater > 0)
                serverCommand("execute at @p run fill ~-8 ~-2 ~-8 ~8 ~3 ~8 air replace water")
            }
            366 -> mc.options.keyUp.setDown(true)
            372 -> {
                check("auto sprint sprints when moving forward (water ${player.isInWater}, ground ${player.onGround()}, food ${player.foodData.foodLevel}, using ${player.isUsingItem})", player.isSprinting)
                mc.options.keyUp.setDown(false)
                AutoSprint.toggle()
            }
            378 -> {
                mc.options.keyUp.setDown(true)
            }
            390 -> {
                check("no sprint with auto sprint off", !player.isSprinting)
                mc.options.keyUp.setDown(false)
                SkyBlockLocation.forced = false
                serverCommand("time set noon")
                listOf(PerformanceHud, KickTimer, CooldownDisplay, CustomCrosshair, CameraUtils, CleanView, Fullbright, SlotBinding)
                    .forEach { if (it.enabled) it.toggle() }
                ModuleManager.saveAll()
            }
            400 -> {
                mc.gui.setScreen(null)
                finish()
            }
        }
    }

    // --- Batch 2 helpers

    private const val TEST_UUID = "00000000-5f00-4000-8000-000000000001"
    private var blockedBefore = 0

    private val gem by lazy { skyblockItem(Items.DIAMOND, "Test Gem") { putString("id", "SKYFART_TEST_GEM"); putString("uuid", TEST_UUID) } }
    private val plain by lazy { skyblockItem(Items.EMERALD, "Plain Item") { putString("id", "SKYFART_TEST_PLAIN"); putString("uuid", "00000000-5f00-4000-8000-000000000002") } }
    private val book by lazy {
        skyblockItem(Items.ENCHANTED_BOOK, "Enchanted Book", listOf("Sharpness VI", "I can see VIP members")) {
            putString("id", "ENCHANTED_BOOK")
            put("enchantments", CompoundTag().apply { putInt("sharpness", 6) })
        }
    }
    private val pet by lazy {
        skyblockItem(Items.PLAYER_HEAD, "[Lvl 100] Ender Dragon") {
            putString("id", "PET")
            putString("petInfo", """{"type":"ENDER_DRAGON","tier":"LEGENDARY","exp":0.0}""")
        }
    }

    private fun skyblockItem(item: Item, name: String, lore: List<String> = emptyList(), data: CompoundTag.() -> Unit): ItemStack {
        val stack = ItemStack(item)
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(CompoundTag().apply(data)))
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name))
        if (lore.isNotEmpty()) stack.set(DataComponents.LORE, ItemLore(lore.map { Component.literal(it) }))
        return stack
    }

    private fun romanNumeralChecks() {
        check("roman: Sharpness VI", RomanNumerals.replace("Sharpness VI") == "Sharpness 6")
        check("roman: colour code before numeral", RomanNumerals.replace("§9Protection §cIV") == "§9Protection §c4")
        check("roman: several numerals", RomanNumerals.replace("Ultimate Wise V, Tier XX (I)") == "Ultimate Wise 5, Tier 20 (1)")
        check("roman: words and pronoun untouched", RomanNumerals.replace("I can see VIP members") == "I can see VIP members")
        check("roman: outside I-XX untouched", RomanNumerals.replace("Level XXI IIII VX") == "Level XXI IIII VX")
        check("roman: all of I-XX round-trip", (1..20).all { RomanNumerals.parse(RomanNumerals.toRoman(it)) == it })
        val styled = RomanNumerals.replace(Component.literal("Speed ").append(Component.literal("II").withStyle(ChatFormatting.RED)))
        val pieces = ArrayList<Pair<String, Style>>()
        styled.visit({ style, text -> pieces += text to style; Optional.empty<Unit>() }, Style.EMPTY)
        check("roman: component keeps styles", styled.string == "Speed 2" && pieces.any { it.first == "2" && it.second.color == TextColor.fromLegacyFormat(ChatFormatting.RED) })
        val tooltip = book.getTooltipLines(Item.TooltipContext.of(mc.level!!), mc.player, TooltipFlag.NORMAL).map { it.string }
        check("roman: item tooltip lore", "Sharpness 6" in tooltip && "I can see VIP members" in tooltip)
    }

    private fun itemDataChecks() {
        check("item data: SkyBlock id and uuid", SkyBlockItem.of(gem)?.let { it.id == "SKYFART_TEST_GEM" && it.uuid == TEST_UUID } == true)
        check("item data: book keys", SkyBlockItem.of(book)?.let { it.bazaarKey == "ENCHANTMENT_SHARPNESS_6" && it.lowestBinKey == "ENCHANTED_BOOK-SHARPNESS-6" } == true)
        check("item data: pet keys", SkyBlockItem.of(pet)?.let { it.lowestBinKey == "PET-ENDER_DRAGON-LEGENDARY" && it.legacyBinKey == "ENDER_DRAGON;4" } == true)
        check("item data: vanilla item has none", SkyBlockItem.of(ItemStack(Items.STONE)) == null)
    }

    /** Selling, trading and salvaging menus block the protected item; a plain chest does not. */
    private fun menuBlockChecks() {
        fun blocks(title: String, menuItems: Map<Int, ItemStack> = emptyMap()): Boolean {
            val screen = fakeChest(title, 3, menuItems)
            val slot = screen.menu.slots.first { it.container is Inventory && it.containerSlot == 0 }
            return ProtectItem.shouldBlockClick(screen, slot, slot.index, 0, ContainerInput.PICKUP)
        }
        val sellButton = ItemStack(Items.HOPPER).apply { set(DataComponents.CUSTOM_NAME, Component.literal("Sell Item")) }
        check("protect: trade menu blocked", blocks("You                  Trader"))
        check("protect: salvage menu blocked", blocks("Salvage Items"))
        check("protect: NPC sell menu blocked", blocks("Farm Merchant", mapOf(22 to sellButton)))
        check("protect: plain chest allowed", !blocks("Chest"))
    }

    // --- Batch 2 fixes and Batch 3 helpers

    private val wand by lazy {
        skyblockItem(Items.BLAZE_ROD, "Test Wand", listOf("§6Ability: Test Blink §e§lRIGHT CLICK", "§7Teleports you.", "§8Mana Cost: §350", "§8Cooldown: §a3s")) {
            putString("id", "SKYFART_TEST_WAND")
        }
    }

    /** Lore as Hypixel sends it: siblings, legacy codes inside strings, numerals split across pieces. */
    private fun romanTreeChecks() {
        fun tree(vararg pieces: Component): Component = Component.empty().also { root -> pieces.forEach { root.append(it) } }
        fun lit(text: String, color: ChatFormatting? = null) = Component.literal(text).let { if (color != null) it.withStyle(color) else it }

        check("roman tree: siblings", RomanNumerals.replace(tree(lit("Sharpness ", ChatFormatting.BLUE), lit("VI", ChatFormatting.BLUE))).string == "Sharpness 6")
        check("roman tree: legacy codes", RomanNumerals.replace(lit("§9Sharpness §9VI")).string == "§9Sharpness §96")
        check("roman tree: Ultimate Wise", RomanNumerals.replace(tree(lit("§d§lUltimate Wise V"))).string == "§d§lUltimate Wise 5")
        check("roman tree: list of enchants", RomanNumerals.replace(tree(lit("§9Growth VI"), lit(", "), lit("§9Protection VI"))).string == "§9Growth 6, §9Protection 6")
        val split = RomanNumerals.replace(tree(lit("Sharpness V", ChatFormatting.BLUE), lit("I", ChatFormatting.RED)))
        check("roman tree: numeral split across siblings (${split.string})", split.string == "Sharpness 6")
        check("roman tree: code inside numeral", ChatFormatting.stripFormatting(RomanNumerals.replace("§9V§9I")) == "6")
        val nested = tree(lit(""), tree(tree(lit("Protection ", ChatFormatting.BLUE).append(lit("IV")))))
        check("roman tree: nested components", RomanNumerals.replace(nested).string == "Protection 4")
        check("roman tree: untouched words", RomanNumerals.replace(tree(lit("§7VIP "), lit("Xmas"))).string == "§7VIP Xmas")

        val item = skyblockItem(Items.DIAMOND_SWORD, "Hyperion") { putString("id", "HYPERION") }
        item.set(DataComponents.LORE, ItemLore(listOf(
            tree(lit("Sharpness ", ChatFormatting.BLUE), lit("VI", ChatFormatting.BLUE), lit(", "), lit("Ultimate Wise V", ChatFormatting.LIGHT_PURPLE)),
            lit("§9Growth VI, §9Protection VI"),
        )))
        val tooltip = item.getTooltipLines(Item.TooltipContext.of(mc.level!!), mc.player, TooltipFlag.NORMAL).map { ChatFormatting.stripFormatting(it.string) }
        check("roman tree: Hypixel item tooltip ($tooltip)", "Sharpness 6, Ultimate Wise 5" in tooltip && "Growth 6, Protection 6" in tooltip)
    }

    private fun finish() {
        log(if (failures == 0) "all checks passed" else "$failures check(s) FAILED")
        log("done, stopping client")
        next(Phase.DONE)
        mc.stop()
    }

    internal fun serverCommand(command: String) {
        val server = mc.singleplayerServer ?: return
        server.execute { server.commands.performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command) }
    }

    /** A client-only chest screen with 3 or 6 [rows] and the given items, not tied to any server menu. */
    internal fun fakeChest(title: String, rows: Int, items: Map<Int, ItemStack>): ContainerScreen {
        val player = mc.player!!
        val container = SimpleContainer(rows * 9)
        for ((slot, stack) in items) container.setItem(slot, stack.copy())
        val menu = if (rows == 6) ChestMenu.sixRows(990, player.inventory, container) else ChestMenu.threeRows(990, player.inventory, container)
        return ContainerScreen(menu, player.inventory, Component.literal(title))
    }

    private fun pressDrop() = KeyMapping.click(InputConstants.getKey(mc.options.keyDrop.saveString()))

    internal fun serverSet(slot: Int, stack: ItemStack) {
        val server = mc.singleplayerServer ?: return
        val uuid = mc.player!!.uuid
        server.execute { server.playerList.getPlayer(uuid)?.inventory?.setItem(slot, stack.copy()) }
    }

    private fun serverItem(slot: Int): ItemStack =
        mc.singleplayerServer?.playerList?.getPlayer(mc.player!!.uuid)?.inventory?.getItem(slot) ?: ItemStack.EMPTY

    private fun next(phase: Phase) {
        this.phase = phase
        tick = 0
    }

    private fun enable(module: Module?) {
        if (module != null && !module.enabled) module.toggle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> setNumber(module: Module, name: String, value: T) where T : Number, T : Comparable<T> {
        (module.settings[name] as NumberSetting<T>).value = value
    }

    internal fun check(name: String, passed: Boolean) {
        if (!passed) failures++
        log("${if (passed) "PASS" else "FAIL"}: $name")
    }

    /** Clicks at ClickGUI coordinates (the GUI is drawn at its own scale, see ClickGUI.init). */
    private fun clickUi(x: Int, y: Int, button: Int) {
        val screen = mc.gui.screen() ?: return
        val scale = SkyFart.clickGUI.uiScale
        val event = MouseButtonEvent(x * scale.toDouble(), y * scale.toDouble(), MouseButtonInfo(button, 0))
        screen.mouseClicked(event, false)
        screen.mouseReleased(event)
    }

    internal fun screenshot(label: String) {
        Screenshot.grab(mc, false)
        log("screenshot taken: $label")
    }

    internal fun log(message: String) = SkyFart.logger.info("$PREFIX $message")
}
