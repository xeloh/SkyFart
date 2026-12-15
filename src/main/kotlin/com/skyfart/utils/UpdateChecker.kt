package com.skyfart.utils

import com.google.gson.JsonParser
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Checks GitHub once per game session for a newer SkyFart release, and on the first Hypixel join prints one welcome
 * line: the version (or the update, with a link) and where to find the commands.
 *
 * The repository comes from `github_repo` in `gradle.properties` (written into `fabric.mod.json`); when it is empty
 * nothing is fetched. The request is a plain public GET to the GitHub API with no player data.
 */
object UpdateChecker {

    private class Release(val tag: String, val url: String)

    /** The newer release, once the check found one. */
    @Volatile private var newer: Release? = null

    /** Whether GitHub answered, so "up to date" is known rather than assumed. */
    @Volatile private var checked = false
    private var welcomed = false

    val repo: String by lazy {
        FabricLoader.getInstance().getModContainer(SkyFart.MOD_ID)
            .map { it.metadata.getCustomValue("skyfart:github_repo")?.asString.orEmpty().trim() }
            .orElse("")
    }

    fun init() {
        check()
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            if (welcomed || mc.currentServer?.ip?.lowercase()?.contains("hypixel.net") != true) return@register
            welcomed = true
            welcomeTicks = WELCOME_DELAY_TICKS
        }
        // Counted in client ticks, so it prints after Hypixel's own join messages instead of among them.
        ClientTickEvents.END_CLIENT_TICK.register {
            if (welcomeTicks <= 0) return@register
            if (--welcomeTicks == 0 && mc.player != null) welcome()
        }
    }

    /** 10 seconds after joining Hypixel. */
    private const val WELCOME_DELAY_TICKS = 200

    /** Ticks left until the welcome line; 0 when none is pending. */
    private var welcomeTicks = 0

    private fun check() {
        if (repo.isEmpty() || !Regex("^[\\w.-]+/[\\w.-]+$").matches(repo)) return
        SkyFart.scope.launch(Dispatchers.IO) {
            runCatching {
                val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()
                val request = HttpRequest.newBuilder(URI("https://api.github.com/repos/$repo/releases/latest"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SkyFart-UpdateChecker")
                    .GET().build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                if (response.statusCode() != 200) return@runCatching
                val json = JsonParser.parseString(response.body()).asJsonObject
                val tag = json.get("tag_name")?.asString ?: return@runCatching
                val url = json.get("html_url")?.asString ?: "https://github.com/$repo/releases/latest"
                if (isNewer(tag, SkyFart.version)) newer = Release(tag, url)
                checked = true
            }.onFailure { SkyFart.logger.info("Update check failed: ${it.message}") }
        }
    }

    /** Whether version [tag] (e.g. `v0.2.0`) is above [current] (e.g. `0.1.0`), comparing numbers part by part. */
    fun isNewer(tag: String, current: String): Boolean {
        fun parts(text: String) = text.trim().removePrefix("v").removePrefix("V").substringBefore('+').substringBefore('-')
            .split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(tag)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun welcome() {
        val update = newer
        if (update != null) {
            modMessage(Component.literal("§a§lNEW VERSION §f§l${update.tag}§a is out! ")
                .append(link("§a§n[Download ${update.tag}]", update.url))
                .append(Component.literal(" §8(you have ${SkyFart.version})")))
        }
        val line = Component.literal("§7Welcome to §fSkyFart ${SkyFart.version}§7. ")
        if (checked && repo.isNotEmpty()) {
            line.append(Component.literal("§8(up to date) §7"))
        }
        line.append(Component.literal("§f/sf help").withStyle { style ->
            style.withClickEvent(ClickEvent.SuggestCommand("/sf help"))
                .withHoverEvent(HoverEvent.ShowText(Component.literal("Click to type /sf help")))
        })
        line.append(Component.literal("§7 lists every command and menu. Updates and bug reports: "))
        line.append(link("§f§n${GITHUB_URL.removePrefix("https://")}", GITHUB_URL))
        modMessage(line)
    }

    private fun link(text: String, url: String): Component = Component.literal(text).withStyle { style ->
        style.withClickEvent(ClickEvent.OpenUrl(URI(url))).withHoverEvent(HoverEvent.ShowText(Component.literal("Open $url")))
    }

    /** The project page, always linked in the welcome line. */
    const val GITHUB_URL = "https://github.com/xeloh/SkyFart"
}
