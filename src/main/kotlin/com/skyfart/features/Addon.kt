package com.skyfart.features

import com.skyfart.clickgui.settings.impl.BooleanSetting
import net.fabricmc.loader.api.FabricLoader

/**
 * Features that are not part of SkyFart itself but built into an edition of it (`README.md`, *Editions*). They are found
 * through the Fabric entrypoint `skyfart:addon`, which the public edition leaves empty, so nothing in here knows them.
 */
interface Addon {
    /** Shown in the menus like SkyFart's own modules, under their category. */
    val modules: List<Module>

    /** Called before any module is registered, so settings added to SkyFart's modules here are loaded and saved with them. */
    fun init()

    /** The steps of the add-on's part of the self-test, run one after another, half a second apart. */
    val selfTest: List<(check: (String, Boolean) -> Unit) -> Unit> get() = emptyList()

    companion object {
        val all: List<Addon> by lazy { FabricLoader.getInstance().getEntrypoints("skyfart:addon", Addon::class.java) }

        fun modules(category: Category): Array<Module> = all.flatMap { it.modules }.filter { it.category == category }.toTypedArray()
    }
}

/** A switch that only an [Addon] adds to this module; [default] without it. */
internal fun Module.optional(name: String, default: Boolean = false): Boolean = (settings[name] as? BooleanSetting)?.value ?: default
