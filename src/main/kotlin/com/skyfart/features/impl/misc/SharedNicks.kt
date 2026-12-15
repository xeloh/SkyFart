package com.skyfart.features.impl.misc

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.skyfart.SkyFart
import com.skyfart.utils.PlayerNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Nicknames other SkyFart users have published, downloaded from a public JSON file:
 * `{ "version": 1, "nicks": { "Username": "&bNickname" } }`.
 *
 * Download only: one plain GET without any player data, in the background, at most every [REFRESH_MS], and only while
 * the player has opted in. If it fails the last list stays and it is tried again later. Written for SkyFart.
 */
object SharedNicks {
    const val DEFAULT_URL = "https://raw.githubusercontent.com/xeloh/SkyFart/HEAD/shared-nicks.json"

    private const val REFRESH_MS = 30 * 60 * 1000L
    private const val MAX_ENTRIES = 5000
    private const val MAX_BYTES = 1_000_000

    /** Username to nickname. Replaced as a whole. */
    @Volatile var nicks: Map<String, String> = emptyMap()
        private set

    @Volatile private var nextFetch = 0L
    @Volatile private var fetchedFrom = ""

    private val client: HttpClient by lazy {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()
    }

    /** Starts a download if one is due. Returns at once. */
    fun refresh(url: String) {
        val now = System.currentTimeMillis()
        if (now < nextFetch && url == fetchedFrom) return
        nextFetch = now + REFRESH_MS
        fetchedFrom = url
        SkyFart.scope.launch(Dispatchers.IO) {
            runCatching {
                val uri = URI(url.trim())
                require(uri.scheme == "https") { "the address must start with https://" }
                val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyFart").GET().build()
                val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
                val bytes = response.body().use { it.readNBytes(MAX_BYTES + 1) }
                require(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
                require(bytes.size <= MAX_BYTES) { "the list is too large" }
                nicks = parse(JsonParser.parseString(String(bytes, Charsets.UTF_8)).asJsonObject)
            }.onFailure { SkyFart.logger.info("Shared nicknames not updated: ${it.message}") }
        }
    }

    private fun parse(json: JsonObject): Map<String, String> =
        json.getAsJsonObject("nicks").entrySet().asSequence()
            .filter { (name, nick) -> PlayerNames.isValid(name) && nick.isJsonPrimitive }
            .map { (name, nick) -> name to Nicknames.colorCodes(nick.asString.filterNot { it.isISOControl() }.take(Nicknames.MAX_LENGTH)) }
            .filter { (_, nick) -> nick.isNotBlank() }
            .take(MAX_ENTRIES)
            .toMap()
}
