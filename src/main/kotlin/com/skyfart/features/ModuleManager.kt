package com.skyfart.features

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.config.ModuleConfig
import com.skyfart.features.impl.chat.ChatBloat
import com.skyfart.features.impl.chat.ChatCommands
import com.skyfart.features.impl.chat.ChatMacros
import com.skyfart.features.impl.hud.CooldownDisplay
import com.skyfart.features.impl.hud.CustomCrosshair
import com.skyfart.features.impl.hud.KickTimer
import com.skyfart.features.impl.hud.PerformanceHud
import com.skyfart.features.impl.misc.AutoSprint
import com.skyfart.features.impl.misc.BorderlessFullscreen
import com.skyfart.features.impl.misc.FarmKeys
import com.skyfart.features.impl.misc.Reconnect
import com.skyfart.features.impl.misc.SoundMixer
import com.skyfart.features.impl.misc.MuteOnAltTab
import com.skyfart.features.impl.overlay.HideHunger
import com.skyfart.features.impl.render.CameraUtils
import com.skyfart.features.impl.render.BlazeSlayer
import com.skyfart.features.impl.render.BlockOutline
import com.skyfart.features.impl.render.DamageSplash
import com.skyfart.features.impl.render.EtherwarpDisplay
import com.skyfart.features.impl.render.SlayerHelper
import com.skyfart.features.impl.render.Fullbright
import com.skyfart.features.impl.render.ItemAnimations
import com.skyfart.features.impl.render.LavaOverlay
import com.skyfart.features.impl.render.DrillFix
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
import com.skyfart.features.impl.inventory.Tweaker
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
        registerModules(
            mainConfig,
            // Chat
            ChatTweaks, ChatMacros, CommandAliases, ChatBloat,
            // Inventory
            ScrollableTooltips, InventoryButtons, InventoryScale, NoCursorReset, Tweaker, StorageOverlay, ProtectItem, SlotBinding,
            ReplaceRomanNumerals, ContainerValue, WardrobeKeybinds, ProfileViewer,
            // HUD (Custom Crosshair has its own menu: /sf crosshair)
            PerformanceHud, CoordinatesHud, KickTimer, CooldownDisplay, HideHunger, CustomCrosshair,
            // Render (Animations & Size has its own menu: /sf animations)
            Fullbright, CameraUtils, BlockOutline, LavaOverlay, HidePlayers, CleanView, CleanMobs, EtherwarpDisplay, ItemAnimations,
            // Combat
            SlayerHelper, BlazeSlayer, DamageSplash, HitParticles,
            // Misc (Sound Mixer has its own menu: /sf sounds)
            ClickGUIModule, Nicknaming, DrillFix, AutoSprint, FarmKeys, MuteOnAltTab, BorderlessFullscreen, Reconnect, SoundMixer,
        )

        // Its own file, with the trigger whitelist in it.
        registerModules(ModuleConfig(File(SkyFart.configDir, "chat_commands.json")), ChatCommands)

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
