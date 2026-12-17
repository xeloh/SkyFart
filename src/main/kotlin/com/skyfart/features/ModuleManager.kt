package com.skyfart.features

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.config.ModuleConfig
import com.skyfart.events.core.EventBus
import com.skyfart.features.impl.dungeon.*
import com.skyfart.features.impl.dungeon.boss.*
import com.skyfart.features.impl.dungeon.dungeonwaypoints.DungeonWaypoints
import com.skyfart.features.impl.dungeon.map.DungeonMap
import com.skyfart.features.impl.dungeon.puzzlesolvers.PuzzleSolvers
import com.skyfart.features.impl.kuudra.*
import com.skyfart.features.impl.chat.ChatBloat
import com.skyfart.features.impl.chat.ChatCommands
import com.skyfart.features.impl.hud.CooldownDisplay
import com.skyfart.features.impl.hud.CustomCrosshair
import com.skyfart.features.impl.hud.KickTimer
import com.skyfart.features.impl.hud.PerformanceHud
import com.skyfart.features.impl.misc.AutoSprint
import com.skyfart.features.impl.misc.BorderlessFullscreen
import com.skyfart.features.impl.misc.FarmKeys
import com.skyfart.features.impl.misc.MiningFixes
import com.skyfart.features.impl.misc.Tweaker
import com.skyfart.features.impl.misc.SoundMixer
import com.skyfart.features.impl.misc.MuteOnAltTab
import com.skyfart.features.impl.hud.MaskTimers
import com.skyfart.features.impl.hud.QuiverDisplay
import com.skyfart.features.impl.render.CameraUtils
import com.skyfart.features.impl.render.BlazeSlayer
import com.skyfart.features.impl.render.BlockOutline
import com.skyfart.features.impl.render.DamageSplash
import com.skyfart.features.impl.render.EtherwarpDisplay
import com.skyfart.features.impl.render.SlayerHelper
import com.skyfart.features.impl.render.Fullbright
import com.skyfart.features.impl.render.ItemAnimations
import com.skyfart.features.impl.render.LavaOverlay
import com.skyfart.features.impl.render.Nicknaming
import com.skyfart.features.impl.render.HidePlayers
import com.skyfart.features.impl.render.HitParticles
import com.skyfart.features.impl.render.CleanMobs
import com.skyfart.features.impl.render.CleanView
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.chat.ChatTweaks
import com.skyfart.features.impl.hud.CoordinatesHud
import com.skyfart.features.impl.inventory.ContainerValue
import com.skyfart.features.impl.inventory.InventoryButtons
import com.skyfart.features.impl.inventory.InventoryScale
import com.skyfart.features.impl.inventory.NoCursorReset
import com.skyfart.features.impl.inventory.ProfileViewer
import com.skyfart.features.impl.inventory.ProtectItem
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals
import com.skyfart.features.impl.inventory.ScrollableTooltips
import com.skyfart.features.impl.inventory.SlotBinding
import com.skyfart.features.impl.inventory.StorageOverlay
import com.skyfart.features.impl.inventory.WardrobeKeybinds
import com.skyfart.features.impl.render.ClickGUIModule
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.DeltaTracker
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import java.io.File

/**
 * # Module Manager
 *
 * Stores all [Modules][Module] and provides functionality to [HUDs][Module.HUD].
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
object ModuleManager {

    /** All modules, where the key is the module's name in lowercase. */
    val modules: LinkedHashMap<String, Module> = linkedMapOf()

    /** All modules under their category. */
    val modulesByCategory: HashMap<Category, ArrayList<Module>> = hashMapOf()

    /** All configurations handled by SkyFart. */
    val configs: HashSet<ModuleConfig> = hashSetOf()

    val keybindSettingsCache: ArrayList<KeybindSetting> = arrayListOf()
    val hudSettingsCache: ArrayList<HUDSetting> = arrayListOf()

    private val HUD_LAYER: Identifier = Identifier.fromNamespaceAndPath(SkyFart.MOD_ID, "skyfart_hud")

    /** `config/skyfart/skyfart-config.json` */
    val mainConfig by lazy { ModuleConfig(File(SkyFart.configDir, "skyfart-config.json")) }

    fun init() {
        Addon.all.forEach { it.init() }
        registerModules(
            mainConfig,
            // Chat
            ChatTweaks, CommandAliases, ChatBloat,
            // Inventory
            ScrollableTooltips, InventoryButtons, InventoryScale, NoCursorReset, StorageOverlay, ProtectItem, SlotBinding,
            ReplaceRomanNumerals, ContainerValue, WardrobeKeybinds, ProfileViewer,
            // HUD (Custom Crosshair has its own menu: /sf crosshair)
            PerformanceHud, CoordinatesHud, KickTimer, CooldownDisplay, MaskTimers, QuiverDisplay, CustomCrosshair,
            // Render (Animations & Size has its own menu: /sf animations)
            Fullbright, CameraUtils, BlockOutline, LavaOverlay, HidePlayers, CleanView, CleanMobs, EtherwarpDisplay, ItemAnimations,
            // Combat
            SlayerHelper, BlazeSlayer, DamageSplash, HitParticles,
            // Dungeons
            DungeonMap, MapInfo, DungeonSplits, RoomClear, SecretClicked, DungeonWaypoints, SecretHitboxes, Highlight, DoorHighlight, BloodCamp, Mimic,
            MageBeam, RagnarockAlerts, PuzzleHud, PuzzleSolvers, LeapMenu, LividSolver, ThornFight, SpiritBear, TerracottaTimer, MaxorCrystals, WithersEsp,
            TickTimers, KingRelics, SimonSays, ArrowAlign, ArrowsDevice, TerminalSolver, TerminalTimes, TerminalEsp, MelodyProgress, TerminalTitles, TerminalsStatus, WitherDragons,
            // Kuudra
            KuudraSplits, KuudraInfo, KuudraDirection, KuudraAlerts, KuudraNametags, SupplyHelper, SupplyProgress, PearlWaypoints, KuudraWaypoints, NoPre, BuildHelper,
            FreshTools, StunTimer, RemovePerks, Vesuvius, KuudraTracker, ChestCap, KuudraKeys,
            // Misc (Click GUI and Sound Mixer have their own menus: /sf gui, /sf sounds)
            ClickGUIModule, Nicknaming, MiningFixes, Tweaker, AutoSprint, FarmKeys, MuteOnAltTab, BorderlessFullscreen, SoundMixer,
            *Addon.all.flatMap { it.modules }.toTypedArray(),
        )

        // Its own file, with the trigger whitelist in it.
        registerModules(ModuleConfig(File(SkyFart.configDir, "chat_commands.json")), ChatCommands)

        ClickGUIModule.loadPausedMenus()

        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, HUD_LAYER, ::render)
    }

    /**
     * Registers modules to the [ModuleManager] and loads their settings from [config].
     */
    fun registerModules(config: ModuleConfig, vararg modules: Module) {
        for (module in modules) {
            val lowercase = module.name.lowercase()
            config.modules[lowercase] = module
            module.config = config
            module.subscribeIfAlwaysActive()
            if (module.enabled && !module.alwaysActive) EventBus.subscribe(module)
            this.modules[lowercase] = module
            this.modulesByCategory.getOrPut(module.category) { arrayListOf() }.add(module)

            module.key?.let { keybind ->
                val setting = KeybindSetting("Keybind", keybind, "Toggles this module.")
                setting.onPress = module::onKeybind
                module.registerSetting(setting)
            }

            for ((_, setting) in module.settings) {
                when (setting) {
                    is KeybindSetting -> keybindSettingsCache.add(setting)
                    is HUDSetting -> hudSettingsCache.add(setting)
                }
            }
        }
        configs.add(config)
        config.load()
    }

    /** Stops every module of [category], or lets the ones that are switched on run again. Their own switches stay as they are. */
    fun pause(category: Category, paused: Boolean) {
        if (category.paused == paused) return
        val on = modulesByCategory[category].orEmpty().filter { it.switchedOn }
        category.paused = paused
        on.forEach { it.enabledChanged() }
        ClickGUIModule.savePausedMenus()
    }

    /** Called from the KeyMapping mixin whenever a key or mouse button is pressed outside a screen. */
    fun onKeyPressed(key: InputConstants.Key) {
        if (key == InputConstants.UNKNOWN) return
        for (setting in keybindSettingsCache) {
            if (setting.boundKey == key) setting.onPress?.invoke()
        }
    }

    fun saveAll() = configs.forEach { it.save() }

    private fun render(graphics: GuiGraphicsExtractor, tickCounter: DeltaTracker) {
        if (mc.level == null || mc.player == null || mc.gui.screen() == HudManager) return
        for (setting in hudSettingsCache) if (setting.isEnabled) setting.draw(graphics)
    }
}
