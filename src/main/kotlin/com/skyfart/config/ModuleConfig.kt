@file:Suppress("unused")

package com.skyfart.config

import com.google.gson.*
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart.ioDispatcher
import com.skyfart.SkyFart.logger
import com.skyfart.SkyFart.scope
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.HUDSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Module
import kotlinx.coroutines.launch
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicReference

/**
 * # ModuleConfig
 *
 * This class handles saving Modules, and their settings, into a JSON format.
 *
 * Ported from Odin (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
class ModuleConfig(file: File) {

    // key is module name in lowercase
    val modules: LinkedHashMap<String, Module> = linkedMapOf()

    private val file: File = file

    /**
     * What the file has for modules and settings this edition does not have, so that another edition finds it again
     * ([com.skyfart.features.Addon]).
     */
    private val unknownModules = LinkedHashMap<String, JsonObject>()
    private val unknownSettings = HashMap<String, JsonObject>()

    private val writing = Any()
    /** What is still to be written. */
    private val pending = AtomicReference<String?>()

    fun load() {
        val jsonArray = try {
            val text = if (file.isFile) file.readText() else ""
            if (text.isBlank()) return else JsonParser.parseString(text).asJsonArray
        } catch (e: Exception) {
            return logger.error("Error loading module config $file", e)
        }

        // Modules merged from older ones: when an old module's entry is still in the file, read every entry of the
        // group (the module's own and the old ones) together. Settings of an entry that was on carry over; an entry
        // that was off has its switches turned off, so nothing the player had disabled turns on. The module is on
        // if any entry was on. A module that was only renamed (one old entry) keeps everything.
        val entries = jsonArray.mapNotNull { runCatching { it.asJsonObject }.getOrNull() }
        val byName = entries.associateBy { it.get("name")?.asString?.lowercase() }
        val migrated = hashSetOf<String>()
        val moved = modules.values.associateWith { takeMoved(it, byName) }
        keepUnknown(entries)
        for (module in this.modules.values) {
            val legacy = module.legacyNames.mapNotNull { byName[it.lowercase()] } + moved.getValue(module)
            if (legacy.isEmpty()) continue
            val group = listOfNotNull(byName[module.name.lowercase()]) + legacy
            val on = group.any { it.get("enabled")?.asBoolean == true }
            // Switches two of the entries have in common: one that was on decides.
            val decided = hashSetOf<String>()
            for (entry in group) {
                val settingObj = entry.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet() ?: emptySet()
                val wasOn = entry.get("enabled")?.asBoolean == true
                // An old module that has its own switch here keeps all its settings; only that switch follows it. If
                // nothing was on, every saved setting is kept and those switches keep their defaults, so turning the
                // merged module on does something.
                val switch = module.legacySwitches[entry.get("name").asString]?.let(module.settings::get)
                for ((key, value) in settingObj) {
                    try {
                        val setting = module.setting(key) ?: continue
                        // Old modules each had a Keybind; one without a key does not clear the key of another.
                        if (setting is KeybindSetting && value.asString == InputConstants.UNKNOWN.name) continue
                        if (wasOn || !on || switch != null) {
                            (setting as? Saving)?.read(value, gson)
                            decided += setting.name
                        } else if (setting is BooleanSetting && setting.name !in decided) setting.value = false
                    } catch (e: Exception) {
                        logger.error("Error migrating setting $key into ${module.name} from config $file", e)
                    }
                }
                if (on) when (switch) {
                    is BooleanSetting -> switch.value = wasOn
                    is HUDSetting -> switch.value.enabled = wasOn
                }
            }
            if (on != module.switchedOn) module.toggle()
            migrated += module.name.lowercase()
        }

        for (modules in jsonArray) {
            try {
                val moduleObj = modules?.asJsonObject ?: continue
                val module = this.modules[moduleObj.get("name").asString.lowercase()] ?: continue
                if (module.name.lowercase() in migrated) continue
                val settingObj = moduleObj.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()
                if (settingObj != null) {
                    for ((key, value) in settingObj) {
                        try {
                            (module.setting(key) as? Saving)?.apply { read(value ?: continue, gson) }
                        } catch (e: Exception) {
                            logger.error("Error loading setting $key of ${module.name} from config $file", e)
                        }
                    }
                }
                if (moduleObj.get("enabled").asBoolean != module.switchedOn) module.toggle()
            } catch (e: Exception) {
                logger.error("Error loading module from config $file", e)
            }
        }
    }

    /**
     * Takes [Module.movedSettings] out of the entries of the modules they were in. Each becomes an entry of its own for
     * the merge in [load], which is on if the setting did something: so it keeps working, and turns nothing on that was off.
     */
    private fun takeMoved(module: Module, byName: Map<String?, JsonObject>): List<JsonObject> =
        module.movedSettings.mapNotNull { (setting, from) ->
            val entry = byName[from.lowercase()] ?: return@mapNotNull null
            val value = (entry.get("settings") as? JsonObject)?.remove(setting) ?: return@mapNotNull null
            val on = entry.get("enabled")?.asBoolean == true && value == JsonPrimitive(true)
            JsonObject().apply {
                addProperty("name", from)
                addProperty("enabled", on)
                add("settings", JsonObject().apply { add(setting, value) })
            }
        }

    private fun keepUnknown(entries: List<JsonObject>) {
        val merged = modules.values.flatMapTo(hashSetOf()) { module -> module.legacyNames.map { it.lowercase() } }
        for (entry in entries) {
            val name = entry.get("name")?.asString?.lowercase() ?: continue
            val module = modules[name]
            if (module == null) {
                if (name !in merged) unknownModules[name] = entry
                continue
            }
            val settings = entry.get("settings") as? JsonObject ?: continue
            val unknown = JsonObject()
            for ((key, value) in settings.entrySet()) if (module.setting(key) == null) unknown.add(key, value)
            if (unknown.size() > 0) unknownSettings[name] = unknown
        }
    }

    fun save() {
        val json = try {
            // reason doing this is better is that
            // using like a custom serializer leaves 'null' in settings that don't save
            // code looks hideous tho, but it fully works
            gson.toJson(JsonArray().apply {
                for ((_, module) in modules) {
                    add(JsonObject().apply {
                        add("name", JsonPrimitive(module.name))
                        add("enabled", JsonPrimitive(module.switchedOn))
                        add("settings", JsonObject().apply {
                            for ((name, setting) in module.settings) {
                                if (setting is Saving) add(name, setting.write(gson))
                            }
                            unknownSettings[module.name.lowercase()]?.entrySet()?.forEach { (name, value) -> add(name, value) }
                        })
                    })
                }
                unknownModules.values.forEach(::add)
            })
        } catch (e: Exception) {
            return logger.error("Error saving module config $file", e)
        }

        pending.set(json)
        // One write at a time, and always the newest: two at once would fight over the temporary file.
        scope.launch(ioDispatcher) { synchronized(writing) {
            val text = pending.getAndSet(null) ?: return@synchronized
            try {
                file.parentFile?.mkdirs()
                val temp = File(file.parentFile, "${file.name}.tmp")
                temp.writeText(text)
                try {
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            } catch (e: Exception) {
                logger.error("Error saving module config $file", e)
            }
        } }
    }

    /** The setting saved as [key], also under its name from before it was renamed. */
    private fun Module.setting(key: String) = settings[key] ?: legacySettings[key]?.let(settings::get)

    private companion object {
        private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    }

    override fun toString(): String {
        return "ModuleConfig(file=$file)"
    }
}