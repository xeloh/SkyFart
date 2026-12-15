package com.skyfart.features.impl.chat

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.skyfart.SkyFart
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents
import java.io.File
import java.util.TreeMap

/**
 * Custom command aliases, e.g. `/dt` -> `/warp dungeon_hub`. Any arguments after the alias are passed on.
 *
 * Stored in `config/skyfart/aliases.json` and edited with `/sf alias add|remove|list`. There is no ClickGUI block and
 * no switch: an alias works for as long as it is in the list.
 */
object CommandAliases : Module(
    name = "Command Aliases",
    category = Category.CHAT,
    description = "Short custom commands that expand to longer ones. Edit them with /sf alias.",
    toggled = true,
) {
    override val inClickGui: Boolean get() = false // edited with /sf alias

    private val file = File(SkyFart.configDir, "aliases.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Alias name (lowercase, no slash) to the command it runs (no slash). */
    val aliases: TreeMap<String, String> = TreeMap()

    private val DEFAULTS = mapOf("dt" to "warp dungeon_hub")

    init {
        load()
        ClientSendMessageEvents.MODIFY_COMMAND.register(::expand)
    }

    /** Expands [command] (without its leading slash) if its first word is an alias. */
    @JvmStatic
    fun expand(command: String): String {
        val name = command.substringBefore(' ')
        val target = aliases[name.lowercase()] ?: return command
        return target + command.substring(name.length)
    }

    fun add(name: String, command: String) {
        aliases[normalize(name)] = command.trim().removePrefix("/")
        save()
    }

    fun remove(name: String): Boolean = (aliases.remove(normalize(name)) != null).also { if (it) save() }

    /** Alias names are stored without leading slashes and in lower case: `/b`, `//b` and `B` are all `b`. */
    fun normalize(name: String): String = name.trim().trimStart('/').trim().lowercase()

    private fun load() {
        aliases.clear()
        if (!file.exists()) {
            aliases.putAll(DEFAULTS)
            save()
            return
        }
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: JsonObject()
            for ((key, value) in json.entrySet()) {
                if (value.isJsonPrimitive) aliases[normalize(key)] = value.asString.removePrefix("/")
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            aliases.forEach(json::addProperty)
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
