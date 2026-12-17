package com.skyfart.utils.skyblock

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.skyfart.SkyFart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Locale

/**
 * Background-cached SkyBlock prices. Everything is fetched off the render thread every [REFRESH_MS] and swapped in
 * whole, so lookups are plain map reads.
 *
 * Sources, all public GET requests without any player data:
 * - Bazaar: `api.hypixel.net/v2/skyblock/bazaar` (no key needed)
 * - Lowest BIN: `lb.tricked.dev/lowestbins`, falling back to `moulberry.codes/lowestbin.json`
 *
 * The refresh only runs while a module that needs prices is enabled (see [request]).
 */
object PriceService {
    private const val REFRESH_MS = 10 * 60 * 1000L
    private const val BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar"
    private const val LOWEST_BIN_URL = "https://lb.tricked.dev/lowestbins"
    private const val LEGACY_BIN_URL = "https://moulberry.codes/lowestbin.json"

    enum class BazaarMode { INSTANT_SELL, INSTANT_BUY }

    private class Snapshot(
        val bazaarSell: Map<String, Double>,
        val bazaarBuy: Map<String, Double>,
        val lowestBin: Map<String, Double>,
        /** Whether [lowestBin] uses the NEU/Moulberry key format. */
        val legacyKeys: Boolean,
    )

    @Volatile private var snapshot = Snapshot(emptyMap(), emptyMap(), emptyMap(), false)

    /** When prices were last fetched successfully, 0 if never. */
    @Volatile var lastUpdate = 0L
        private set

    private var job: Job? = null

    /** Set by [setPrices]: fixed prices, nothing is fetched. */
    private var fixed = false
    private var lastRequest = 0L

    private val client: HttpClient by lazy {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()
    }

    val hasPrices: Boolean get() = snapshot.bazaarSell.isNotEmpty() || snapshot.lowestBin.isNotEmpty()

    /**
     * Marks prices as needed. Starts the background refresh if it is not running; it stops itself after
     * [REFRESH_MS] without a request.
     */
    fun request() {
        lastRequest = System.currentTimeMillis()
        if (fixed || job?.isActive == true) return
        job = SkyFart.scope.launch(Dispatchers.IO) {
            while (isActive) {
                refresh()
                delay(REFRESH_MS)
                if (System.currentTimeMillis() - lastRequest > REFRESH_MS) break
            }
        }
    }

    /** The value of one item, or null if no source knows it. */
    fun price(item: SkyBlockItem, mode: BazaarMode = BazaarMode.INSTANT_SELL): Double? {
        val data = snapshot
        val bazaar = if (mode == BazaarMode.INSTANT_SELL) data.bazaarSell else data.bazaarBuy
        bazaar[item.bazaarKey]?.let { return it }
        return data.lowestBin[if (data.legacyKeys) item.legacyBinKey else item.lowestBinKey]
    }

    /**
     * The value of an item by its lowest-BIN key (`HYPERION`, `ENCHANTED_BOOK-SHARPNESS-6`, `ESSENCE_CRIMSON`),
     * or null if no source knows it. Books are looked up in the Bazaar under its own key.
     */
    fun price(key: String, mode: BazaarMode = BazaarMode.INSTANT_SELL): Double? {
        val data = snapshot
        val bazaarKey = if (key.startsWith("ENCHANTED_BOOK-")) "ENCHANTMENT_" + key.removePrefix("ENCHANTED_BOOK-").replace('-', '_') else key
        (if (mode == BazaarMode.INSTANT_SELL) data.bazaarSell else data.bazaarBuy)[bazaarKey]?.let { return it }
        data.lowestBin[key]?.let { return it }
        return if (data.legacyKeys) data.lowestBin[key.removePrefix("ENCHANTED_BOOK-").replace('-', ';')] else null
    }

    /** Replaces all prices and stops fetching, for the self-test. */
    internal fun setPrices(bazaar: Map<String, Double>, lowestBin: Map<String, Double>) {
        fixed = true
        job?.cancel()
        snapshot = Snapshot(bazaar, bazaar, lowestBin, false)
        lastUpdate = System.currentTimeMillis()
    }

    private fun refresh() {
        val old = snapshot
        val bazaar = runCatching { fetchBazaar() }
            .onFailure { SkyFart.logger.warn("Bazaar prices unavailable: ${it.message}") }.getOrNull()
        var legacy = false
        val lowestBin = runCatching { fetchPrices(LOWEST_BIN_URL) }.recoverCatching {
            legacy = true
            fetchPrices(LEGACY_BIN_URL)
        }.onFailure { SkyFart.logger.warn("Lowest BIN prices unavailable: ${it.message}") }.getOrNull()

        if (fixed || (bazaar == null && lowestBin == null)) return
        snapshot = Snapshot(
            bazaar?.first ?: old.bazaarSell,
            bazaar?.second ?: old.bazaarBuy,
            lowestBin ?: old.lowestBin,
            if (lowestBin != null) legacy else old.legacyKeys,
        )
        lastUpdate = System.currentTimeMillis()
        SkyFart.logger.info("Prices updated: ${snapshot.bazaarSell.size} Bazaar, ${snapshot.lowestBin.size} lowest BIN")
    }

    private fun get(url: String): String {
        val request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(30))
            .header("User-Agent", "SkyFart/${SkyFart.version}")
            .header("Accept", "application/json")
            .GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "HTTP ${response.statusCode()} from ${URI.create(url).host}" }
        return response.body()
    }

    /** A flat `{id: price}` object. */
    private fun fetchPrices(url: String): Map<String, Double> {
        val json = JsonParser.parseString(get(url)).asJsonObject
        val map = HashMap<String, Double>(json.size() * 2)
        for ((key, value) in json.entrySet()) {
            if (value.isJsonPrimitive && value.asJsonPrimitive.isNumber) map[key] = value.asDouble
        }
        check(map.isNotEmpty()) { "no prices from ${URI.create(url).host}" }
        return map
    }

    /** Instant-sell and instant-buy prices per product, from each product's `quick_status`. */
    private fun fetchBazaar(): Pair<Map<String, Double>, Map<String, Double>> {
        val json = JsonParser.parseString(get(BAZAAR_URL)).asJsonObject
        check(json.get("success")?.asBoolean == true) { "Bazaar request was not successful" }
        val sell = HashMap<String, Double>()
        val buy = HashMap<String, Double>()
        for ((id, product) in json.getAsJsonObject("products").entrySet()) {
            val status = (product as? JsonObject)?.getAsJsonObject("quick_status") ?: continue
            status.get("sellPrice")?.asDouble?.takeIf { it > 0 }?.let { sell[id] = it }
            status.get("buyPrice")?.asDouble?.takeIf { it > 0 }?.let { buy[id] = it }
        }
        return sell to buy
    }

    /** `1234567.8` → `1.23M`. */
    fun formatCoins(value: Double): String = when {
        value >= 1e9 -> String.format(Locale.ROOT, "%.2fB", value / 1e9)
        value >= 1e6 -> String.format(Locale.ROOT, "%.2fM", value / 1e6)
        value >= 1e3 -> String.format(Locale.ROOT, "%.1fK", value / 1e3)
        else -> String.format(Locale.ROOT, "%.0f", value)
    }
}
