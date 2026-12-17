package com.skyfart.features

/**
 * A group of modules. [x]/[y] are the default position of its ClickGUI panel; without a [panel] its modules are in a menu
 * of their own (`/sf dungeon`, `/sf kuudra`).
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
@ConsistentCopyVisibility
data class Category private constructor(val name: String, val x: Int, val y: Int, val panel: Boolean) {

    /**
     * The Master Switch of `/sf dungeon` and `/sf kuudra` is off: no module of this category runs, whatever its own
     * switch says ([Module.enabled]). Saved by `ClickGUIModule`, changed with `ModuleManager.pause`.
     */
    var paused: Boolean = false
        internal set

    companion object {

        /** All categories, in panel order, with the key being the name. */
        val categories: LinkedHashMap<String, Category> = linkedMapOf()

        // Panels are 160 wide; the default ClickGUI size leaves ~960 units of width on a 1080p screen, so five columns
        // are centered there. The two shortest panels (Chat, Combat) share the first one.
        @JvmField val CHAT = custom("Chat", 60, 10)
        @JvmField val COMBAT = custom("Combat", 60, 140)
        @JvmField val INVENTORY = custom("Inventory", 230, 10)
        @JvmField val RENDER = custom("Render", 400, 10)
        @JvmField val HUD = custom("HUD", 570, 10)
        @JvmField val MISC = custom("Misc", 740, 10)
        @JvmField val DUNGEONS = custom("Dungeons", 0, 0, panel = false)
        @JvmField val KUUDRA = custom("Kuudra", 0, 0, panel = false)

        /**
         * Returns a category with the name provided.
         *
         * If a category with the same name has already been made, it won't reallocate.
         * Otherwise, it will be added to [categories].
         */
        fun custom(name: String, x: Int, y: Int, panel: Boolean = true): Category = categories.getOrPut(name) { Category(name, x, y, panel) }

        /** The categories with a ClickGUI panel. */
        val panels: List<Category> get() = categories.values.filter { it.panel }
    }
}
