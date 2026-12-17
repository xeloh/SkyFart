package com.skyfart.utils.skyblock

import com.google.gson.JsonParser
import com.skyfart.SkyFart
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Whether Mayor Paul's EZPZ perk (+10 dungeon score) is active, from Hypixel's public election data. Call it off the
 * game threads only; the answer is kept for [CACHE_MS]. Nothing about the player is sent.
 *
 * Follows Odin's `WebUtils.hasBonusPaulScore` (BSD-3-Clause, Copyright (c) 2025, odtheking).
 */
object MayorService {
    private const val URL = "https://api.hypixel.net/v2/resources/skyblock/election"
    private const val CACHE_MS = 30 * 60 * 1000L

    private var cached = false
    private var fetchedAt = 0L

    private val client: HttpClient by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build() }

    @Synchronized
    fun hasBonusPaulScore(): Boolean {
        if (fetchedAt != 0L && System.currentTimeMillis() - fetchedAt < CACHE_MS) return cached
        runCatching {
            val request = HttpRequest.newBuilder(URI.create(URL)).timeout(Duration.ofSeconds(10))
                .header("User-Agent", "SkyFart/${SkyFart.version}").GET().build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
            val mayor = JsonParser.parseString(response.body()).asJsonObject.getAsJsonObject("mayor")
            cached = mayor?.get("name")?.asString == "Paul" &&
                mayor.getAsJsonArray("perks")?.any { it.asJsonObject.get("name")?.asString == "EZPZ" } == true
            fetchedAt = System.currentTimeMillis()
        }.onFailure { SkyFart.logger.warn("Mayor data unavailable: ${it.message}") }
        return cached
    }
}
