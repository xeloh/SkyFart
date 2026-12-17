package com.skyfart

import com.skyfart.clickgui.ClickGUI
import com.skyfart.clickgui.ui.Panel
import com.skyfart.commands.AnimationsCommand
import com.skyfart.commands.ProtectItemCommand
import com.skyfart.commands.PersonalBestCommands
import com.skyfart.commands.StatCommands
import com.skyfart.commands.SkyFartCommand
import com.skyfart.dev.DevTools
import com.skyfart.dev.SelfTest
import com.skyfart.features.Category
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.inventory.ContainerHooks
import com.skyfart.events.EventDispatcher
import com.skyfart.events.core.EventBus
import com.skyfart.features.impl.dungeon.map.DungeonScan
import com.skyfart.ui.CustomGUIImpl
import com.skyfart.utils.handlers.TickTasks
import com.skyfart.utils.skyblock.KuudraUtils
import com.skyfart.utils.skyblock.LocationUtils
import com.skyfart.utils.skyblock.ActionBarListener
import com.skyfart.utils.skyblock.PersonalBestTracker
import com.skyfart.utils.skyblock.SplitsManager
import com.skyfart.utils.skyblock.dungeon.DungeonListener
import com.skyfart.utils.skyblock.dungeon.terminals.TerminalUtils
import com.skyfart.utils.ServerStats
import com.skyfart.utils.UpdateChecker
import com.skyfart.utils.skyblock.PartyTracker
import com.skyfart.utils.skyblock.SlayerTracker
import com.skyfart.utils.skyblock.SocialLists
import com.skyfart.features.impl.render.ClickGUIModule
import com.skyfart.utils.render.CustomRenderPipelines
import com.skyfart.utils.render.WorldRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.owdding.skyblockpv.SkyBlockPv
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import java.io.File

object SkyFart : ClientModInitializer {

    const val MOD_ID = "skyfart"
    const val MOD_NAME = "SkyFart"

    val logger: Logger = LogManager.getLogger(MOD_NAME)

    @JvmStatic
    val mc: Minecraft get() = Minecraft.getInstance()

    val scope = CoroutineScope(SupervisorJob())
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    /** `config/skyfart/` */
    val configDir: File by lazy {
        FabricLoader.getInstance().configDir.resolve(MOD_ID).toFile().also { dir ->
            if (dir.isFile) dir.delete()
            dir.mkdirs()
        }
    }

    val version: String by lazy {
        FabricLoader.getInstance().getModContainer(MOD_ID).map { it.metadata.version.friendlyString }.orElse("dev")
    }

    val clickGUI: ClickGUI by lazy {
        ClickGUIModule.dropOldLayout()
        ClickGUI(Category.panels.mapNotNull { category ->
            val modules = ModuleManager.modules.values.filter { it.category == category && it.inClickGui }.ifEmpty { return@mapNotNull null }
            val data = ClickGUIModule.panelSetting.getOrPut(category.name) { ClickGUIModule.PanelData(category.x, category.y) }
            Panel(category, modules, data)
        })
    }

    /** Screen to open on the next client tick (commands run while the chat screen is still closing). */
    private var pendingScreen: Screen? = null

    fun openScreen(screen: Screen) {
        pendingScreen = screen
    }

    /** Opens the ClickGUI, only while on Hypixel SkyBlock. */
    fun openClickGui() {
        if (!com.skyfart.utils.skyblock.SkyBlockLocation.inSkyBlock) {
            com.skyfart.utils.modMessage("§f[SkyFart] §7You must be in Hypixel SkyBlock to open the menu.", prefix = "")
            return
        }
        openScreen(clickGUI)
    }

    override fun onInitializeClient() {
        CustomRenderPipelines.init()
        WorldRenderer.init()
        listOf(
            EventDispatcher, TickTasks, LocationUtils, KuudraUtils, DungeonListener, DungeonScan,
            ActionBarListener, SplitsManager, PersonalBestTracker, TerminalUtils, PartyTracker, CustomGUIImpl,
        ).forEach(EventBus::subscribe)
        ModuleManager.init()
        DevTools.init()
        ContainerHooks.init()
        ServerStats.init()
        SlayerTracker.init()
        PartyTracker.init()
        SocialLists.init()
        UpdateChecker.init()
        SelfTest.init()

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            SkyFartCommand.register(dispatcher)
            AnimationsCommand.register(dispatcher)
            StatCommands.register(dispatcher)
            PersonalBestCommands.register(dispatcher)
        }
        ProtectItemCommand.init()

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            pendingScreen?.let {
                pendingScreen = null
                client.setScreenAndShow(it)
            }
        }

        SkyBlockPv.onInitializeClient()

        logger.info("$MOD_NAME $version initialized with ${ModuleManager.modules.size} modules")
    }
}
