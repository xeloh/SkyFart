package com.skyfart.features.impl.inventory

import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import me.owdding.skyblockpv.SkyBlockPv
import me.owdding.skyblockpv.config.NeuConfigScreen
import me.owdding.skyblockpv.screens.BasePvScreen
import net.minecraft.client.gui.screens.Screen

/**
 * The switch of the built-in profile viewer (`me.owdding.skyblockpv`), in `/sf gui`. The viewer keeps its own settings screen
 * and config files. The commands (`/sf pv`, `/pv`, `/sfpv`, `/sbpv`) work whether this is on or off; the switch is for
 * what the viewer adds elsewhere: chat links, Party Finder messages, and its buttons in menus.
 */
object ProfileViewer : Module(
    name = "Profile Viewer",
    category = Category.INVENTORY,
    description = "Shows a player's SkyBlock profile: /sf pv or /pv [player]. The commands always work; turning this off removes the viewer's chat links, Party Finder messages and menu buttons.",
    key = null,
    toggled = true,
) {
    override val inClickGui: Boolean get() = false // in the menu of /sf gui

    init {
        +ActionSetting("Open Settings", "Opens the Profile Viewer's own settings: pages, currency, chat links and more.", ::openSettings)
        +ActionSetting("View My Profile", "Opens your own profile. Only on SkyBlock.") { SkyBlockPv.open(null) }
        +KeybindSetting("Settings Key", InputConstants.UNKNOWN, "Opens the Profile Viewer's settings.").onPress(::openSettings)
        +KeybindSetting("My Profile Key", InputConstants.UNKNOWN, "Opens your own profile. Only on SkyBlock.").onPress { SkyBlockPv.open(null) }
    }

    fun openSettings() = SkyFart.openScreen(NeuConfigScreen(mc.gui.screen()))

    /**
     * True while a Profile Viewer screen is drawn (`ScreenMixin`). It shows items as they are on SkyBlock, so the looks
     * of `/sf customize` and No SkyBlock Textures are left out; the world behind it keeps them.
     */
    @JvmStatic
    var drawing = false
        private set

    @JvmStatic
    fun draw(screen: Screen, draw: Runnable) {
        val before = drawing
        // An open dropdown draws the viewer as its background, inside its own drawing.
        if (screen is BasePvScreen || screen is NeuConfigScreen) drawing = true
        try {
            draw.run()
        } finally {
            drawing = before
        }
    }
}
