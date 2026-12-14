package com.skyfart.dev

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.HudManager
import com.skyfart.features.ModuleManager
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import org.spongepowered.asm.mixin.MixinEnvironment

/**
 * Development-only startup check, enabled with the environment variable `SKYFART_SELFTEST=1`
 * (only in a development environment, e.g. `gradlew :26.3:runClient`).
 *
 * Once the title screen is up it: audits every mixin (forces all targets to load, so a broken
 * injector fails here instead of later), opens the ClickGUI with a few modules enabled and one
 * expanded, takes a screenshot, opens the HUD editor, takes another screenshot, then quits.
 * Everything is logged with the `[SkyFart SelfTest]` prefix.
 */
object SelfTest {

    private const val PREFIX = "[SkyFart SelfTest]"
    private var tick = -1

    val enabled: Boolean
        get() = FabricLoader.getInstance().isDevelopmentEnvironment && System.getenv("SKYFART_SELFTEST") == "1"

    fun init() {
        if (!enabled) return
        SkyFart.logger.info("$PREFIX enabled")
        ClientTickEvents.END_CLIENT_TICK.register { step() }
    }

    private fun step() {
        if (tick < 0) {
            if (mc.gui.screen() !is TitleScreen || mc.gui.overlay() != null) return
            tick = 0
        }
        when (tick++) {
            0 -> {
                SkyFart.logger.info("$PREFIX title screen reached, auditing mixins")
                MixinEnvironment.getCurrentEnvironment().audit()
                SkyFart.logger.info("$PREFIX mixin audit complete")
                for (name in listOf("test render", "fps display", "coordinates", "test overlay")) {
                    ModuleManager.modules[name]?.takeIf { !it.enabled }?.toggle()
                }
                mc.setScreenAndShow(SkyFart.clickGUI)
            }
            // Right-click the first module row of the Render panel to expand its settings.
            20 -> clickUi(600, 41, InputConstants.MOUSE_BUTTON_RIGHT)
            // ...and the FPS Display row of the HUD panel (has a switch).
            25 -> clickUi(430, 62, InputConstants.MOUSE_BUTTON_RIGHT)
            50 -> screenshot("clickgui")
            60 -> mc.setScreenAndShow(HudManager)
            90 -> screenshot("hud editor")
            100 -> {
                SkyFart.logger.info("$PREFIX done, stopping client")
                mc.stop()
            }
        }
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
        SkyFart.logger.info("$PREFIX screenshot taken: $label")
    }
}
