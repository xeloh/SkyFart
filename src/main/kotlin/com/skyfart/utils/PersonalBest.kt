/*
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md.
 */
package com.skyfart.utils

import com.skyfart.clickgui.settings.impl.MapSetting
import com.skyfart.dev.DevTools
import com.skyfart.features.Module

/** [practice]: the times are from a simulator, so they are kept even while `/sf dev` pretends a place. */
class PersonalBest(private val module: Module, name: String, private val practice: Boolean = false) {

    private val mapSetting = module.registerSetting(MapSetting(name, mutableMapOf<String, Float>()))
    /**
     * Updates the personal best for a specific puzzle
     * 
     * @param name The name of the puzzle
     * @param time The new time achieved
     * @param unit The unit of measurement for display
     * @param message The message prefix to display
     */
    fun time(name: String, time: Float, unit: String = "s§7!", message: String, sendMessage: Boolean = true) {
        val oldPB = mapSetting.value[name] ?: 9999f

        val msg = if (!practice && DevTools.location != DevTools.Location.REAL) "§8(test run, not saved)"
        else if (oldPB > time) {
            set(name, time)
            "§7(§d§lNew PB§r§7)" + if (oldPB < 9999f) " Old PB was §8$oldPB" else ""
        } else "§8(§7$oldPB§8)"
        if (sendMessage) modMessage("$message$time$unit $msg")
    }

    /** Every best time, in seconds. */
    val times: Map<String, Float> get() = mapSetting.value

    fun get(index: String): Float? = mapSetting.value[index]

    fun set(index: String, time: Float) {
        mapSetting.value[index] = time
        module.config?.save()
    }

    fun reset() {
        mapSetting.value.clear()
        module.config?.save()
    }
}
