package com.skyfart.features.impl.customize

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.common.collect.LinkedHashMultimap
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import com.skyfart.SkyFart
import com.skyfart.features.impl.inventory.ProfileViewer
import com.skyfart.features.impl.render.SkyBlockTextures
import com.skyfart.utils.skyblock.SkyBlockItem
import net.minecraft.core.component.DataComponentType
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
 * Items are bound strictly by their SkyBlock `uuid`, so only that exact item changes. A change for every item with the
 * same SkyBlock id exists only when the player turns on *Apply to All of This Item Type* (off by default); there is
 * no silent fallback to the SkyBlock or vanilla id. Saved in `config/skyfart/custom_items.json`.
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
        /**
         * *Override SkyBlock Texture*: drop the item model Hypixel's resource pack gives the item, which is drawn instead
         * of whatever the vanilla item type looks like.
         */
        var overrideTexture: Boolean = true,
        /** The SkyBlock id this look was copied from, e.g. `HYPERION`; [type], [skull] and [dye] are then that item's. */
        var skyBlockId: String? = null,
        /** The model [skyBlockId] has in Hypixel's resource pack, drawn while [overrideTexture] is off. */
        var model: String? = null,
    ) {
        val isEmpty: Boolean get() = type == null && skull == null && dye == null && dyeName == null
    }

    private val file = File(SkyFart.configDir, "custom_items.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    /**
     * Changes by key: `uuid:<uuid>` for one exact item, or `type:<SkyBlock id>` for every item of a type, which
     * exists only when the player turned on *Apply to All of This Item Type* for it.
     */
    val entries: LinkedHashMap<String, Custom> = linkedMapOf()

    /** Bumped on every change, so cached copies are rebuilt. */
    private var version = 0

    /** [result] is null when the item is unchanged: the value must never point at its own key, or it is never freed. */
    private class Cached(val version: Int, val noTextures: Boolean, val result: ItemStack?, val animatedDye: SkyBlockDyes.Dye?)

    /** Changed copies by source stack (identity). Weak, so stacks that are gone drop out. */
    private val cache = WeakHashMap<ItemStack, Cached>()

    init {
        load()
    }

    /**
     * The SkyBlock `uuid` and `id` of [stack], read from its custom data (top-level `uuid` and `id` string keys,
     * as Hypixel sends them on 26.x). Null fields when the item has none.
     */
    class Ids(val uuid: String?, val id: String?)

    fun idsOf(stack: ItemStack): Ids {
        if (stack.isEmpty) return Ids(null, null)
        val item = SkyBlockItem.of(stack) ?: return Ids(null, null)
        return Ids(item.uuid?.trim()?.ifEmpty { null }, item.id.ifEmpty { null })
    }

    /** The key of this exact item, or null when it has no SkyBlock uuid (it can then only be changed type-wide). */
    fun itemKey(stack: ItemStack): String? = idsOf(stack).uuid?.let { "uuid:$it" }

    /** The key for every item with the same SkyBlock id, or null for items without one. */
    fun typeKey(stack: ItemStack): String? = idsOf(stack).id?.let { "type:$it" }

    /** The key edits go to: the item's own, or its type's when [allOfType]. */
    fun keyFor(stack: ItemStack, allOfType: Boolean): String? = if (allOfType) typeKey(stack) else itemKey(stack)

    /** What is drawn for [stack]: its own change, else its type's change (only present when opted in). */
    fun get(stack: ItemStack): Custom? = itemKey(stack)?.let { entries[it] } ?: typeKey(stack)?.let { entries[it] }

    fun get(key: String): Custom? = entries[key]

    /** The entry under [key], made if missing. */
    fun edit(key: String, label: String): Custom = entries.getOrPut(key) { Custom(label = label) }

    /** Call after changing the entry under [key]. */
    fun changed(key: String) {
        if (entries[key]?.isEmpty == true) entries.remove(key)
        version++
        save()
    }

    fun remove(key: String): Boolean {
        val removed = entries.remove(key) != null
        if (removed) {
            version++
            save()
        }
        return removed
    }

    /** Resets the held item: its own change, or, if it has none, its type's. */
    fun reset(stack: ItemStack): Boolean =
        itemKey(stack)?.let(::remove) == true || typeKey(stack)?.let(::remove) == true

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

    /** Whether [stack] is a piece of leather armor, the items SkyBlock dyes go on. */
    fun isLeatherArmor(stack: ItemStack): Boolean = stack.item in LEATHER_ARMOR

    private val LEATHER_ARMOR = setOf(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS)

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
        if (ProfileViewer.drawing) return stack
        val noTextures = SkyBlockTextures.disabled
        if ((entries.isEmpty() && !noTextures) || stack.isEmpty) return stack
        var cached = cache[stack]
        if (cached == null || cached.version != version || cached.noTextures != noTextures) {
            val custom = get(stack)
            val dye = custom?.dyeName?.let(SkyBlockDyes::byName)?.takeIf { it.animated }
            val result = when {
                custom != null -> build(stack, custom)
                noTextures && SkyBlockTextures.strips(stack) -> stack.copy().also(::useVanillaTexture)
                else -> null
            }
            cached = Cached(version, noTextures, result, dye)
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
        val model = custom.model?.let(Identifier::tryParse)
        // An item that is only paper underneath keeps its texture until it gets another look.
        val onlyPaper = custom.type == null && custom.skull == null && stack.`is`(Items.PAPER)
        if ((custom.overrideTexture || custom.skyBlockId != null) && !onlyPaper) useVanillaTexture(copy)
        if (!custom.overrideTexture && model != null) copy.set(DataComponents.ITEM_MODEL, model)
        return copy
    }

    /**
     * Copying an item keeps every component Hypixel set, and its item model is drawn instead of what the item type
     * looks like. Equippable does the same for armor while it is worn.
     */
    private fun useVanillaTexture(stack: ItemStack) {
        useDefault(stack, DataComponents.ITEM_MODEL)
        useDefault(stack, DataComponents.CUSTOM_MODEL_DATA)
        useDefault(stack, DataComponents.EQUIPPABLE)
    }

    /** Gives [stack] the [component] a plain item of its type has (none, if a plain one has none). */
    private fun <T : Any> useDefault(stack: ItemStack, component: DataComponentType<T>) {
        stack.set(component, stack.item.components().get(component))
    }

    /** A player head with the skin of a base64 `textures` value. */
    fun head(value: String): ItemStack = ItemStack(Items.PLAYER_HEAD).apply { set(DataComponents.PROFILE, profileOf(value)) }

    /** The base64 `textures` value of a player head, if it has one. */
    fun skullOf(stack: ItemStack): String? =
        stack.get(DataComponents.PROFILE)?.partialProfile()?.properties?.get("textures")?.firstOrNull()?.value

    private fun profileOf(value: String): ResolvableProfile {
        val properties = LinkedHashMultimap.create<String, Property>()
        properties.put("textures", Property("textures", value))
        // A stable id per texture, so the skin cache reuses it.
        val id = UUID.nameUUIDFromBytes(value.toByteArray())
        return ResolvableProfile.createResolved(GameProfile(id, "SkyFartHead", PropertyMap(properties)))
    }

    private fun load() {
        if (!file.exists()) return
        var dropped = 0
        runCatching {
            val json = gson.fromJson(file.readText(), JsonObject::class.java) ?: return
            for ((key, value) in json.entrySet()) {
                // Entries bound by SkyBlock or vanilla id came from an old silent fallback that changed every item of a
                // type; they are dropped. Only per-item (uuid) and opted-in type-wide entries are kept.
                if (!key.startsWith("uuid:") && !key.startsWith("type:")) {
                    dropped++
                    continue
                }
                val obj = value.asJsonObject
                val custom = Custom(
                    label = obj.get("label")?.asString ?: "",
                    type = obj.get("type")?.asString,
                    skull = obj.get("skull")?.asString,
                    dye = obj.get("dye")?.asString?.removePrefix("#")?.toIntOrNull(16),
                    dyeName = obj.get("dyeName")?.asString,
                    overrideTexture = obj.get("overrideTexture")?.asBoolean ?: true,
                    skyBlockId = obj.get("skyBlockId")?.asString,
                    model = obj.get("model")?.asString,
                )
                if (!custom.isEmpty) entries[key] = custom
            }
        }.onFailure { SkyFart.logger.error("Failed to read ${file.name}", it) }
        if (dropped > 0) {
            SkyFart.logger.info("Dropped $dropped type-wide custom item entries from an older version")
            save()
        }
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
                    addProperty("overrideTexture", custom.overrideTexture)
                    custom.skyBlockId?.let { addProperty("skyBlockId", it) }
                    custom.model?.let { addProperty("model", it) }
                })
            }
            file.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${file.name}", it) }
    }
}
