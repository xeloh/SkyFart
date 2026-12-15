package com.skyfart.features.impl.customize

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.common.collect.LinkedHashMultimap
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import com.skyfart.SkyFart
import com.skyfart.utils.skyblock.SkyBlockItem
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.DyedItemColor
import net.minecraft.world.item.component.ResolvableProfile
import java.io.File
import java.util.Base64
import java.util.UUID
import java.util.WeakHashMap

/**
 * Client-side looks for single items (`/sf customize`): another vanilla item type, a player head texture, or a
 * SkyBlock dye. Only drawing changes; the real item, its tooltip and what the server knows stay the same.
 *
 * Items are bound by their SkyBlock `uuid`, so one exact item is changed; items without one (stackables) are bound by
 * their SkyBlock id, and vanilla items by their item id. Saved in `config/skyfart/custom_items.json`.
 *
 * Hooks: `ItemModelResolverMixin` (every drawn item: menus, hands, dropped), `HumanoidMobRendererMixin` (worn armor)
 * and `LivingEntityRendererMixin` (worn heads). Written for SkyFart.
 */
object CustomItems {

    class Custom(
        /** What the item is shown as, for the menu and `/sf customize` messages. */
        var label: String = "",
        /** Vanilla item id to draw instead, e.g. `minecraft:diamond_sword`. */
        var type: String? = null,
        /** Base64 `textures` value for player heads. */
        var skull: String? = null,
        /** Dye color (RGB), or a SkyBlock dye by name ([dyeName], which wins so animated dyes animate). */
        var dye: Int? = null,
        var dyeName: String? = null,
    ) {
        val isEmpty: Boolean get() = type == null && skull == null && dye == null && dyeName == null
    }

    private val file = File(SkyFart.configDir, "custom_items.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Changes by key ([keyOf]). */
    val entries: LinkedHashMap<String, Custom> = linkedMapOf()

    /** Bumped on every change, so cached copies are rebuilt. */
    private var version = 0

    /** [result] is null when the item is unchanged: the value must never point at its own key, or it is never freed. */
    private class Cached(val version: Int, val result: ItemStack?, val animatedDye: SkyBlockDyes.Dye?)

    /** Changed copies by source stack (identity). Weak, so stacks that are gone drop out. */
    private val cache = WeakHashMap<ItemStack, Cached>()

    init {
        load()
    }

    /** The key [stack] is bound by: `uuid:<uuid>`, `id:<SkyBlock id>` or `item:<vanilla id>`. */
    fun keyOf(stack: ItemStack): String? {
        if (stack.isEmpty) return null
        val item = SkyBlockItem.of(stack)
        if (item != null && item.id.isNotEmpty()) return item.uuid?.let { "uuid:$it" } ?: "id:${item.id}"
        return "item:${BuiltInRegistries.ITEM.getKey(stack.item)}"
    }

    fun get(stack: ItemStack): Custom? = keyOf(stack)?.let { entries[it] }

    /** The changed entry for [stack], made if missing. */
    fun edit(stack: ItemStack): Custom? {
        val key = keyOf(stack) ?: return null
        return entries.getOrPut(key) { Custom(label = stack.hoverName.string) }
    }

    /** Call after changing an entry from [edit]. */
    fun changed(stack: ItemStack) {
        val key = keyOf(stack) ?: return
        if (entries[key]?.isEmpty == true) entries.remove(key)
        version++
        save()
    }

    fun reset(stack: ItemStack): Boolean {
        val key = keyOf(stack) ?: return false
        val removed = entries.remove(key) != null
        if (removed) {
            version++
            save()
        }
        return removed
    }

    fun clearAll(): Int {
        val count = entries.size
        entries.clear()
        version++
        save()
        return count
    }

    /** The vanilla item for an id typed by the player (`diamond_sword` or `minecraft:diamond_sword`). */
    fun itemFor(id: String): Item? {
        val location = Identifier.tryParse(id.trim().lowercase()) ?: return null
        return BuiltInRegistries.ITEM.getOptional(location).orElse(null)?.takeIf { it != Items.AIR }
    }

    /** Whether the item, as shown, takes a dye (leather armor and horse armor). */
    fun dyeable(stack: ItemStack): Boolean = stack.item in DYEABLE || stack.has(DataComponents.DYED_COLOR)

    private val DYEABLE = setOf(
        Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS,
        Items.LEATHER_HORSE_ARMOR, Items.WOLF_ARMOR,
    )

    /**
     * Turns what a player types into a head texture value: a base64 value as it is, or a skin URL or texture hash
     * (from `textures.minecraft.net`) wrapped into one. Null if it is none of these.
     */
    fun skullValue(input: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return null
        val hash = Regex("""^(?:https?://textures\.minecraft\.net/texture/)?([0-9a-fA-F]{32,128})$""").find(text)?.groupValues?.get(1)
        if (hash != null) {
            val json = """{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/$hash"}}}"""
            return Base64.getEncoder().encodeToString(json.toByteArray())
        }
        val decoded = runCatching { String(Base64.getDecoder().decode(text)) }.getOrNull() ?: return null
        return text.takeIf { "textures" in decoded }
    }

    /** The stack to draw for [stack]: itself, or a changed copy. Called for every drawn item, so it is cheap when unused. */
    @JvmStatic
    fun apply(stack: ItemStack): ItemStack {
        if (entries.isEmpty() || stack.isEmpty) return stack
        var cached = cache[stack]
        if (cached == null || cached.version != version) {
            val custom = get(stack)
            val dye = custom?.dyeName?.let(SkyBlockDyes::byName)?.takeIf { it.animated }
            cached = Cached(version, custom?.let { build(stack, it) }, dye)
            cache[stack] = cached
        }
        val result = cached.result ?: return stack
        // Animated dyes change color every frame.
        cached.animatedDye?.let { result.set(DataComponents.DYED_COLOR, DyedItemColor(SkyBlockDyes.colorNow(it))) }
        return result
    }

    private fun build(stack: ItemStack, custom: Custom): ItemStack {
        var copy = custom.type?.let(::itemFor)?.let { stack.transmuteCopy(it) } ?: stack.copy()
        custom.skull?.let { value ->
            if (copy.item != Items.PLAYER_HEAD) copy = copy.transmuteCopy(Items.PLAYER_HEAD)
            copy.set(DataComponents.PROFILE, profileOf(value))
        }
        val dye = custom.dyeName?.let(SkyBlockDyes::byName)?.hex ?: custom.dye
        if (dye != null) copy.set(DataComponents.DYED_COLOR, DyedItemColor(dye))
        return copy
    }

    private fun profileOf(value: String): ResolvableProfile {
        val properties = LinkedHashMultimap.create<String, Property>()
        properties.put("textures", Property("textures", value))
        // A stable id per texture, so the skin cache reuses it.
        val id = UUID.nameUUIDFromBytes(value.toByteArray())
        return ResolvableProfile.createResolved(GameProfile(id, "SkyFartHead", PropertyMap(properties)))
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            for ((key, value) in json.entrySet()) {
                val obj = value.asJsonObject
                val custom = Custom(
                    label = obj.get("label")?.asString ?: "",
                    type = obj.get("type")?.asString,
                    skull = obj.get("skull")?.asString,
                    dye = obj.get("dye")?.asString?.removePrefix("#")?.toIntOrNull(16),
                    dyeName = obj.get("dyeName")?.asString,
                )
                if (!custom.isEmpty) entries[key] = custom
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
    }

    private fun save() {
        runCatching {
            file.parentFile.mkdirs()
            val json = JsonObject()
            for ((key, custom) in entries) {
                json.add(key, JsonObject().apply {
                    addProperty("label", custom.label)
                    custom.type?.let { addProperty("type", it) }
                    custom.skull?.let { addProperty("skull", it) }
                    custom.dye?.let { addProperty("dye", "#%06X".format(it)) }
                    custom.dyeName?.let { addProperty("dyeName", it) }
                })
            }
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
