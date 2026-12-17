package com.skyfart.utils.skyblock

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.utils.PlayerNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * A player's public Catacombs stats from the official Hypixel API, fetched in the background and kept for
 * [CACHE_MS]. Hypixel only answers with an API key, which the player enters themselves (Chat Commands); it is sent to
 * `api.hypixel.net` and nowhere else, and nothing is fetched without one.
 *
 * Which profile fields hold what, and the Catacombs level table, follow Odin (BSD-3-Clause, Copyright (c) 2025,
 * odtheking).
 */
object DungeonStats {
    private const val CACHE_MS = 10 * 60 * 1000L

    class Run(val floor: String, val millis: Long, val rank: String) {
        override fun toString(): String = "$floor %d:%02d".format(millis / 60_000, millis / 1000 % 60) + if (rank.isEmpty()) "" else " ($rank)"
    }

    class Stats(val name: String, val level: Double, val classes: Map<String, Double>, val secrets: Long, val best: Run?)

    /** A problem worth telling the player about. */
    private class Problem(message: String) : Exception(message)

    private val cache = ConcurrentHashMap<String, Pair<Long, Stats>>()

    private val client: HttpClient by lazy {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    }

    /** Looks up [name] and calls [onDone] on the client thread with the stats, or null and what went wrong. */
    fun request(name: String, apiKey: String, onDone: (Stats?, String?) -> Unit) {
        val cached = cache[name.lowercase()]
        if (cached != null && System.currentTimeMillis() - cached.first < CACHE_MS) return onDone(cached.second, null)
        if (apiKey.isBlank()) return onDone(null, "Dungeon stats need a Hypixel API key: create one on developer.hypixel.net and paste it under Chat Commands.")
        val online = mc.connection?.onlinePlayers?.firstOrNull { it.profile.name.equals(name, true) }?.profile?.id
        val known = if (name.equals(mc.user.name, true)) mc.user.profileId else online
        SkyFart.scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val uuid = known?.toString()?.replace("-", "") ?: lookUp(name)
                val body = get("https://api.hypixel.net/v2/skyblock/profiles?uuid=$uuid", apiKey.trim())
                parse(name, uuid, body) ?: throw Problem("$name has no public SkyBlock dungeon stats.")
            }
            result.onSuccess {
                if (cache.size > 200) cache.clear()
                cache[name.lowercase()] = System.currentTimeMillis() to it
            }.onFailure { if (it !is Problem) SkyFart.logger.warn("Dungeon stats request failed: ${it.javaClass.simpleName}") }
            mc.execute { onDone(result.getOrNull(), result.exceptionOrNull()?.let { (it as? Problem)?.message ?: "Could not reach the Hypixel API." }) }
        }
    }

    private fun lookUp(name: String): String {
        if (!PlayerNames.isValid(name)) throw Problem("\"$name\" is not a player name.")
        val body = get("https://api.minecraftservices.com/minecraft/profile/lookup/name/$name", null)
        return body.get("id")?.asString?.takeIf { id -> id.all { it.isLetterOrDigit() } } ?: throw Problem("No player named $name.")
    }

    private fun get(url: String, apiKey: String?): JsonObject {
        val request = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyFart")
        if (apiKey != null) {
            if (apiKey.any { it.code !in 33..126 }) throw Problem("The Hypixel API key is not valid.")
            request.header("API-Key", apiKey)
        }
        val response = client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString())
        when (response.statusCode()) {
            200 -> Unit
            403 -> throw Problem("Hypixel did not accept the API key. Development keys expire; create a new one on developer.hypixel.net.")
            404 -> throw Problem("Player not found.")
            429 -> throw Problem("Too many Hypixel API requests, try again in a few minutes.")
            else -> throw Problem("The server answered with error ${response.statusCode()}.")
        }
        return JsonParser.parseString(response.body()).asJsonObject
    }

    private fun JsonObject.child(name: String): JsonObject? = get(name)?.takeIf { it.isJsonObject }?.asJsonObject
    private fun JsonObject.number(name: String): Double? = get(name)?.takeIf { it.isJsonPrimitive }?.asDouble

    private fun parse(name: String, uuid: String, json: JsonObject): Stats? {
        val profiles = json.get("profiles")?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asJsonObject } ?: return null
        val profile = profiles.firstOrNull { it.get("selected")?.asBoolean == true } ?: profiles.firstOrNull() ?: return null
        val dungeons = profile.child("members")?.child(uuid)?.child("dungeons") ?: return null
        val types = dungeons.child("dungeon_types")
        val normal = types?.child("catacombs")
        val master = types?.child("master_catacombs")
        val classes = dungeons.child("player_classes")
        return Stats(
            name,
            level(normal?.number("experience") ?: 0.0),
            CLASSES.associateWith { level(classes?.child(it)?.number("experience") ?: 0.0) },
            dungeons.number("secrets")?.toLong() ?: 0L,
            best(master, "M") ?: best(normal, "F"),
        )
    }

    /** The fastest run on the highest floor completed. */
    private fun best(type: JsonObject?, prefix: String): Run? {
        for (floor in 7 downTo 1) {
            for ((field, rank) in listOf("fastest_time_s_plus" to "S+", "fastest_time_s" to "S", "fastest_time" to "")) {
                val millis = type?.child(field)?.number("$floor") ?: continue
                if (millis > 0) return Run("$prefix$floor", millis.toLong(), rank)
            }
        }
        return null
    }

    val CLASSES = listOf("healer", "mage", "berserk", "archer", "tank")

    private val LEVELS = intArrayOf(
        50, 75, 110, 160, 230, 330, 470, 670, 950, 1340, 1890, 2665, 3760, 5260, 7380, 10300, 14400, 20000, 27600, 38000,
        52500, 71500, 97000, 132000, 180000, 243000, 328000, 445000, 600000, 800000, 1065000, 1410000, 1900000, 2500000,
        3300000, 4300000, 5600000, 7200000, 9200000, 12000000, 15000000, 19000000, 24000000, 30000000, 38000000, 48000000,
        60000000, 75000000, 93000000, 116250000,
    )

    /** The Catacombs or class level for [xp], past 50 as Hypixel counts it on. */
    fun level(xp: Double): Double {
        var left = xp.coerceAtLeast(0.0)
        LEVELS.forEachIndexed { level, needed ->
            if (left < needed) return level + left / needed
            left -= needed
        }
        return LEVELS.size + left / 200_000_000
    }
}
