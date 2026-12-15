package com.skyfart.utils

/** Minecraft usernames as they appear in Hypixel chat. */
object PlayerNames {
    private val valid = Regex("^[A-Za-z0-9_]{1,16}$")

    /** An optional `[RANK] ` prefix, for use inside chat patterns. */
    const val RANK = """(?:\[[^\]]*] )?"""

    /** A captured username. */
    const val NAME = """(\w{1,16})"""

    fun isValid(name: String): Boolean = valid.matches(name)
}
