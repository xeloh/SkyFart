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

        // Panels are 160 wide; the default ClickGUI size leaves ~960 units of width on a 1080p screen, so five panels
        // sit in the top row and the sixth goes under the shortest one (Chat).
        @JvmField val CHAT = custom("Chat", 10, 10)
        @JvmField val INVENTORY = custom("Inventory", 180, 10)
        @JvmField val HUD = custom("HUD", 350, 10)
        @JvmField val RENDER = custom("Render", 520, 10)
        @JvmField val SKYBLOCK = custom("SkyBlock", 690, 10)
        @JvmField val AUDIO_MISC = custom("Audio & Misc", 10, 200)

        /**
         * Returns a category with the name provided.
         *
         * If a category with the same name has already been made, it won't reallocate.
         * Otherwise, it will be added to [categories].
         */
        fun custom(name: String, x: Int, y: Int): Category = categories.getOrPut(name) { Category(name, x, y) }
    }
}
