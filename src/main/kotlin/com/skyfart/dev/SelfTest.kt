package com.skyfart.dev

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.features.impl.chat.CommandAliases
import com.skyfart.features.impl.chat.CompactChat
import com.skyfart.features.impl.chat.CopyChat
import com.skyfart.features.impl.chat.TransparentChat
import com.skyfart.features.impl.inventory.ContainerBackground
import com.skyfart.features.impl.inventory.InventoryScale
import com.skyfart.features.impl.inventory.ScrollableTooltips
import com.skyfart.features.impl.inventory.Tweaker
import com.skyfart.mixin.AbstractContainerScreenAccessor
import com.skyfart.mixin.ChatComponentAccessor
import com.skyfart.mixin.MouseHandlerAccessor
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.spongepowered.asm.mixin.MixinEnvironment
import kotlin.math.ceil

/**
 * Development-only startup check, enabled with the environment variable `SKYFART_SELFTEST=1`
 * (only in a development environment, e.g. `gradlew :26.3:runClient`).
 *
 * 1. Title screen: audits every mixin (forces all targets to load, so a broken injector fails here),
 *    screenshots the ClickGUI and the HUD editor.
 * 2. Creates a fresh singleplayer world and checks the Batch 1 features there (Compact Chat, Copy Chat,
 *    Transparent Chat, Command Aliases, Inventory Scale, Container Background, Tweaker, Scrollable Tooltips),
 *    with screenshots of the chat and the inventory, then quits.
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

    val enabled: Boolean
        get() = FabricLoader.getInstance().isDevelopmentEnvironment && System.getenv("SKYFART_SELFTEST") == "1"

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
            Phase.WORLD -> worldStep()
            Phase.DONE -> Unit
        }
    }

    private fun titleStep() {
        when (tick++) {
            0 -> {
                log("title screen reached, auditing mixins")
                MixinEnvironment.getCurrentEnvironment().audit()
                log("mixin audit complete")
                for (name in listOf("test render", "fps display", "coordinates", "test overlay")) enable(ModuleManager.modules[name])
                mc.setScreenAndShow(SkyFart.clickGUI)
            }
            // Expand the first Render module and the FPS Display row of the HUD panel.
            20 -> clickUi(600, 41, InputConstants.MOUSE_BUTTON_RIGHT)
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
        when (tick++) {
            40 -> {
                listOf(CompactChat, CopyChat, TransparentChat, CommandAliases, ContainerBackground, InventoryScale, ScrollableTooltips, Tweaker).forEach(::enable)
                setNumber(InventoryScale, "Scale", 0.75f)
                setNumber(ContainerBackground, "Opacity", 0)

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
                log(if (failures == 0) "all checks passed" else "$failures check(s) FAILED")
                log("done, stopping client")
                next(Phase.DONE)
                mc.stop()
            }
        }
    }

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

    private fun check(name: String, passed: Boolean) {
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

    private fun screenshot(label: String) {
        Screenshot.grab(mc, false)
        log("screenshot taken: $label")
    }

    private fun log(message: String) = SkyFart.logger.info("$PREFIX $message")
}
