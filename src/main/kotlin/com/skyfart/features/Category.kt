package com.skyfart.features

/**
 * A ClickGUI panel. [x]/[y] are the panel's default position.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
@ConsistentCopyVisibility
data class Category private constructor(val name: String, val x: Int, val y: Int) {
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

        /**
         * Returns a category with the name provided.
         *
         * If a category with the same name has already been made, it won't reallocate.
         * Otherwise, it will be added to [categories].
         */
        fun custom(name: String, x: Int, y: Int): Category = categories.getOrPut(name) { Category(name, x, y) }
    }
}
