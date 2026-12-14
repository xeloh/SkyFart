package com.skyfart.features.impl.inventory

import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import kotlinx.coroutines.launch
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.world.item.ItemStack
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.TreeMap
import java.util.TreeSet
import java.util.UUID

/**
 * Ender Chest and Backpack pages as they were last seen, per Minecraft account, in
 * `config/skyfart/storage/<uuid>.nbt`.
 *
 * Page index: 0-8 are Ender Chest pages 1-9, 9-26 are Backpacks 1-18 (the layout of Hypixel's `/storage` menu;
 * this page model follows LayBalt-QOL's storage overlay, credited in THIRD_PARTY_NOTICES.md).
 */
object StorageCache {
    const val ENDER_CHEST_PAGES = 9
    const val PAGES = 27

    /** Cached contents per page, without the menu's top navigation row. */
    val pages: TreeMap<Int, List<ItemStack>> = TreeMap()

    /** Pages the overview showed as unlocked, even if never opened. */
    val known: TreeSet<Int> = TreeSet()

    private var loadedFor: UUID? = null
    private var dirty = false
    private var lastSave = 0L

    fun name(page: Int): String =
        if (page < ENDER_CHEST_PAGES) "Ender Chest ${page + 1}" else "Backpack ${page - ENDER_CHEST_PAGES + 1}"

    /** The command that opens [page]. */
    fun command(page: Int): String =
        if (page < ENDER_CHEST_PAGES) "enderchest ${page + 1}" else "backpack ${page - ENDER_CHEST_PAGES + 1}"

    /** All pages to show, in order. */
    fun shownPages(): List<Int> = (known + pages.keys).toSortedSet().toList()

    fun update(page: Int, items: List<ItemStack>) {
        ensureLoaded()
        val old = pages[page]
        if (old != null && old.size == items.size && old.indices.all { ItemStack.matches(old[it], items[it]) }) return
        pages[page] = items.map(ItemStack::copy)
        known.add(page)
        dirty = true
    }

    fun setKnown(pages: Collection<Int>, locked: Collection<Int>) {
        ensureLoaded()
        if (known.addAll(pages)) dirty = true
        for (page in locked) {
            if (known.remove(page) || this.pages.remove(page) != null) dirty = true
        }
    }

    /** Saves at most every few seconds, or right away with [force]. */
    fun saveIfDirty(force: Boolean = false) {
        if (!dirty) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSave < 5000) return
        val uuid = loadedFor ?: return
        val registries = registries() ?: return
        dirty = false
        lastSave = now

        // Items are encoded here on the client thread; only the file write runs in the background.
        val ops = registries.createSerializationContext(NbtOps.INSTANCE)
        val root = CompoundTag()
        root.putIntArray("known", known.toIntArray())
        for ((page, items) in pages) {
            val list = ListTag()
            for (stack in items) {
                list.add(ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).result().orElseGet { CompoundTag() })
            }
            root.put("page_$page", list)
        }
        val file = file(uuid)
        SkyFart.scope.launch(SkyFart.ioDispatcher) {
            runCatching {
                file.parentFile.mkdirs()
                val temp = File(file.parentFile, "${file.name}.tmp")
                NbtIo.writeCompressed(root, temp.toPath())
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.onFailure { SkyFart.logger.error("Failed to save the storage cache", it) }
        }
    }

    /** Loads the cache of the current account, once per account. */
    fun ensureLoaded() {
        val uuid = mc.user.profileId
        if (loadedFor == uuid) return
        val registries = registries() ?: return
        loadedFor = uuid
        pages.clear()
        known.clear()
        dirty = false
        val file = file(uuid)
        if (!file.exists()) return
        runCatching {
            val root = NbtIo.readCompressed(file.toPath(), NbtAccounter.uncompressedQuota())
            root.getIntArray("known").ifPresent { known.addAll(it.filter { page -> page in 0 until PAGES }) }
            val ops = registries.createSerializationContext(NbtOps.INSTANCE)
            for (page in 0 until PAGES) {
                val list = root.getList("page_$page").orElse(null) ?: continue
                pages[page] = list.map { ItemStack.OPTIONAL_CODEC.parse(ops, it).result().orElse(ItemStack.EMPTY) }
            }
        }.onFailure { SkyFart.logger.error("Failed to read the storage cache", it) }
    }

    private fun registries(): HolderLookup.Provider? = mc.level?.registryAccess() ?: mc.connection?.registryAccess()

    private fun file(uuid: UUID) = File(SkyFart.configDir, "storage/$uuid.nbt")
}
