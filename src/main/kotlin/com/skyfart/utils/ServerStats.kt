package com.skyfart.utils

import com.skyfart.SkyFart.mc
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.util.Util
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket
import java.util.ArrayDeque

/**
 * Server TPS and ping, measured on the client.
 *
 * - TPS: the server sends a time update every 20 ticks, so 20 divided by the seconds between two updates is the
 *   tick rate. The last [SAMPLES] values are averaged.
 * - Ping: while [wantPing] is set, a ping request (the packet the vanilla F3 chart uses) is sent every
 *   [PING_INTERVAL] ms and the round trip of its answer is measured. Until the first answer the tab-list latency
 *   is used.
 */
object ServerStats {
    private const val SAMPLES = 10
    private const val PING_INTERVAL = 2000L

    private val tpsSamples = ArrayDeque<Double>()
    private var lastTimeUpdate = 0L

    /** Average server TPS, or null before two time updates have arrived. */
    @Volatile
    var tps: Double? = null
        private set

    /** [tps] for chat. */
    val tpsText: String get() = tps?.let { "%.1f".format(it) } ?: "still measuring"

    /** Number of time updates seen since joining, for the self-test. */
    @Volatile
    var timeUpdates = 0
        private set

    /** Last measured round trip in ms, or null if none yet. */
    @Volatile
    var measuredPing: Long? = null
        private set

    /** Set by the ping HUD each frame it is shown, so requests are only sent while someone looks at them. */
    @Volatile
    var wantPing = false

    private val sent = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()
    private var lastPingSent = 0L

    private class Waiting(val sentAt: Long, val onDone: (Long?) -> Unit)

    /** One-off measurements by ping request id, see [measurePing]. */
    private val waiting = java.util.concurrent.ConcurrentHashMap<Long, Waiting>()

    /** Measures the ping once, right now, and calls [onDone] on the client thread (null if it cannot be known). */
    fun measurePing(onDone: (Long?) -> Unit) {
        val connection = mc.connection ?: return onDone(null)
        // The id is the send time, as vanilla's F3 ping chart expects of every answer.
        var id = Util.getMillis()
        while (waiting.putIfAbsent(id, Waiting(Util.getMillis(), onDone)) != null) id--
        connection.send(ServerboundPingRequestPacket(id))
    }

    fun init() {
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> reset() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset() }
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
    }

    private fun reset() {
        synchronized(tpsSamples) { tpsSamples.clear() }
        lastTimeUpdate = 0L
        tps = null
        timeUpdates = 0
        measuredPing = null
        sent.clear()
        waiting.clear()
    }

    private fun tick() {
        // No answer for 3 seconds: fall back to the tab-list latency.
        for ((id, entry) in waiting) {
            if (Util.getMillis() - entry.sentAt > 3000 && waiting.remove(id, entry)) entry.onDone(ping)
        }
        if (!wantPing) return
        wantPing = false
        val connection = mc.connection ?: return
        val now = Util.getMillis()
        if (now - lastPingSent < PING_INTERVAL) return
        lastPingSent = now
        if (sent.size > 8) sent.clear()
        sent.add(now)
        connection.send(ServerboundPingRequestPacket(now))
    }

    /** Called (on the client thread) for every time update packet. */
    @JvmStatic
    fun onTimeUpdate() {
        val now = System.nanoTime()
        timeUpdates++
        val last = lastTimeUpdate
        lastTimeUpdate = now
        if (last == 0L) return
        val seconds = (now - last) / 1_000_000_000.0
        if (seconds <= 0.0) return
        val sample = (20.0 / seconds).coerceIn(0.0, 20.0)
        synchronized(tpsSamples) {
            tpsSamples.addLast(sample)
            while (tpsSamples.size > SAMPLES) tpsSamples.removeFirst()
            tps = tpsSamples.average()
        }
    }

    /** Called for every pong; only answers to SkyFart's own requests are measured. */
    @JvmStatic
    fun onPong(time: Long) {
        waiting.remove(time)?.let { entry ->
            val millis = (Util.getMillis() - entry.sentAt).coerceAtLeast(0L)
            measuredPing = millis
            mc.execute { entry.onDone(millis) }
            return
        }
        if (!sent.remove(time)) return
        measuredPing = (Util.getMillis() - time).coerceAtLeast(0L)
    }

    /** The measured ping, or the tab-list latency until one is measured. */
    val ping: Long?
        get() = measuredPing ?: mc.player?.let { mc.connection?.getPlayerInfo(it.uuid)?.latency?.toLong() }
}
