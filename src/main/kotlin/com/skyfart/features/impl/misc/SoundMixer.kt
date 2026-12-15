package com.skyfart.features.impl.misc

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource
import java.io.File

/**
 * Sound Mixer: a volume (0-100 %) and a mute switch for every single sound, set in a searchable menu
 * (`/sf sounds`), saved in `config/skyfart/sound_mixer.json`. The volume hook also applies Mute Game Audio on Alt
 * Tab ([MuteOnAltTab]). Hook: `SoundEngineMixin` (the volume a sound starts with and keeps while playing).
 * Written for SkyFart.
 */
object SoundMixer : Module(
    name = "Sound Mixer",
    category = Category.AUDIO_MISC,
    description = "Volume and mute for each sound, in a searchable menu (/sf sounds).",
) {
    override val inClickGui: Boolean get() = false // its own menu

    private val openMenu by ActionSetting("Open Mixer", desc = "Opens the Sound Mixer (also /sf sounds).") { SoundMixerScreen.open() }
    private val menuKey = +KeybindSetting("Mixer Key", InputConstants.UNKNOWN, "Opens the Sound Mixer.").onPress { SoundMixerScreen.open() }

    class Entry(var volume: Int = 100, var muted: Boolean = false) {
        val isDefault get() = volume == 100 && !muted
    }

    /** Sounds the player changed, by sound id. */
    val entries = LinkedHashMap<String, Entry>()

    /** The sounds heard most recently, newest first. */
    val recent = ArrayDeque<String>()
    private const val RECENT = 40

    private val file = File(SkyFart.configDir, "sound_mixer.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var appliedKey = ""

    init {
        load()
        ClientTickEvents.END_CLIENT_TICK.register {
            // Sounds already playing take a new volume when the mixer, focus or the background volume changes.
            val key = "$enabled|${MuteOnAltTab.stateKey()}"
            if (key != appliedKey) {
                appliedKey = key
                refresh()
            }
        }
    }

    fun entry(id: String): Entry = entries[id] ?: Entry()

    /** Changes a volume without writing the file (a slider drag sends many); [persist] writes it. */
    fun setVolume(id: String, volume: Int) = update(id, write = false) { it.volume = volume.coerceIn(0, 100) }

    fun persist() = save()

    fun setMuted(id: String, muted: Boolean) = update(id) { it.muted = muted }

    fun resetAll() {
        entries.clear()
        save()
        refresh()
    }

    private fun update(id: String, write: Boolean = true, change: (Entry) -> Unit) {
        val entry = entries.getOrPut(id) { Entry() }
        change(entry)
        if (entry.isDefault) entries.remove(id)
        if (write) save()
        refresh()
    }

    private fun refresh() {
        if (mc.level != null || mc.gui.screen() != null) mc.soundManager.refreshCategoryVolume(SoundSource.MASTER)
    }

    private val CATEGORIES = setOf("entity", "block", "item", "ambient", "music", "music_disc", "ui", "weather", "event", "enchant", "particle")

    /** A readable name for a sound id: `minecraft:entity.ender_dragon.hurt` becomes `Ender Dragon Hurt`. */
    fun displayName(id: String): String {
        val parts = id.substringAfter(':').split('.').toMutableList()
        if (parts.size > 1 && parts[0] in CATEGORIES) parts.removeAt(0)
        return parts.flatMap { it.split('_', '/') }.filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }
    }

    /** Mixer volume for [instance], applied on top of vanilla's [volume]. */
    @JvmStatic
    fun volume(instance: SoundInstance, volume: Float): Float {
        var result = volume * MuteOnAltTab.factor()
        if (enabled) entries[instance.identifier.toString()]?.let { result *= if (it.muted) 0f else it.volume / 100f }
        return result
    }

    /** Remembers [instance] for the menu's Recently Played list. */
    @JvmStatic
    fun played(instance: SoundInstance) {
        val id = instance.identifier.toString()
        if (recent.firstOrNull() == id) return
        recent.remove(id)
        recent.addFirst(id)
        while (recent.size > RECENT) recent.removeLast()
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            json.getAsJsonObject("sounds")?.entrySet()?.forEach { (id, value) ->
                val obj = value.asJsonObject
                val entry = Entry(obj.get("volume")?.asInt?.coerceIn(0, 100) ?: 100, obj.get("muted")?.asBoolean ?: false)
                if (!entry.isDefault) entries[id] = entry
            }
        }.onFailure { SkyFart.logger.warn("Could not read sound_mixer.json", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val sounds = JsonObject()
            for ((id, entry) in entries.toSortedMap()) sounds.add(id, JsonObject().apply {
                addProperty("volume", entry.volume)
                addProperty("muted", entry.muted)
            })
            file.writeText(gson.toJson(JsonObject().apply { add("sounds", sounds) }))
        }.onFailure { SkyFart.logger.warn("Could not save sound_mixer.json", it) }
    }
}
