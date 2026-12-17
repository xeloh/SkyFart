package com.skyfart.dev

import com.skyfart.utils.modMessage
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket
import net.minecraft.network.protocol.game.ServerboundChatPacket
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket

/**
 * Watches what the client sends to the server, for `/sf dev` and the self-test.
 *
 * Every outbound packet passes `Connection.send`, where `mixin/dev/ConnectionDevMixin` hands it to [onSend]. A packet
 * is SkyFart's when SkyFart code is on the call stack that sent it ([origin]): that is true for a command a feature
 * sends and false for your own click or typed command, even if a feature looked at it on the way.
 *
 * - [log]: SkyFart's packets are listed in the menu and printed in chat.
 * - [logVanilla]: the game's own are listed too, without movement and other constant traffic.
 * - [mask]: commands, chat messages, menu clicks and key presses made by SkyFart are stopped before the game handles
 *   them, and any other packet of SkyFart's before it leaves. Each is printed as "Masked action".
 *
 * While all of these are off, the cost is one check per packet.
 */
object PacketMonitor {

    class Entry(val time: Long, val packet: String, val detail: String, val origin: String?, val masked: Boolean)

    private const val KEPT = 200
    private const val PREFIX = "§f[SkyFart Dev] §7"

    /** Sent all the time while you play, whatever you do: not worth a line. */
    private val CONSTANT = setOf(
        "MovePlayer", "MoveVehicle", "PaddleBoat", "PlayerInput", "ClientTickEnd", "AcceptTeleportation", "KeepAlive", "Pong",
        "ChunkBatchReceived", "ChatAck",
    )

    @Volatile
    var log = false
        set(value) {
            field = value
            changed()
        }

    @Volatile
    var logVanilla = false
        set(value) {
            field = value
            changed()
        }

    @JvmStatic
    @Volatile
    var mask = false
        set(value) {
            field = value
            changed()
        }

    @Volatile
    private var active = false

    /** Counts of every packet by name and [origin], while the self-test records. */
    private var recording: MutableMap<Pair<String, String?>, Int>? = null

    private val entries = ArrayDeque<Entry>()
    private val lastPrinted = HashMap<String, Long>()

    /** The newest packets last. */
    val recent: List<Entry> get() = synchronized(entries) { entries.toList() }

    fun clear() = synchronized(entries) { entries.clear() }

    internal fun restore(log: Boolean, logVanilla: Boolean, mask: Boolean) {
        this.log = log
        this.logVanilla = logVanilla
        this.mask = mask
    }

    private fun changed() {
        active = log || logVanilla || mask || recording != null
    }

    // --- hooks

    /** Called for every packet about to be sent on any connection. True stops it. */
    @JvmStatic
    fun onSend(packet: Packet<*>): Boolean {
        // The singleplayer server sends through the same class.
        if (!active || packet.type().flow() != PacketFlow.SERVERBOUND) return false
        val origin = origin()
        val name = nameOf(packet)
        val masked = mask && origin != null
        synchronized(entries) {
            if (!masked) recording?.merge(name to origin, 1, Int::plus)
        }
        when {
            masked -> masked(name, detailOf(packet), origin)
            origin != null -> if (log) {
                val entry = add(name, detailOf(packet), origin, false)
                print("sent:$name:$origin", "Sent §f$name§7${entry.detail.ifNotEmpty { " ($it)" }} from §f$origin")
            }
            logVanilla && name !in CONSTANT -> add(name, detailOf(packet), null, false)
        }
        return masked
    }

    /** Called before the game carries out an action. True stops it, because SkyFart started it while [mask] is on. */
    @JvmStatic
    fun maskAction(action: String): Boolean {
        if (!mask) return false
        val origin = origin() ?: return false
        masked(action, "", origin)
        return true
    }

    /** For features that change whether a key counts as held, inside the game's own input code. */
    @JvmStatic
    fun maskKey(feature: String, key: String): Boolean {
        if (!mask) return false
        val now = System.currentTimeMillis()
        // Asked every tick while the key is held.
        if (now - (synchronized(entries) { lastPrinted["key:$feature"] } ?: 0L) > 1000) {
            synchronized(entries) { lastPrinted["key:$feature"] = now }
            add("$key key", "", feature, true)
            modMessage("Masked action: §f$key key§7 from §f$feature", PREFIX)
        }
        return true
    }

    private fun masked(action: String, detail: String, origin: String) {
        add(action, detail, origin, true)
        print("masked:$action:$detail:$origin", "Masked action: §f$action§7${detail.ifNotEmpty { " ($it)" }} from §f$origin")
    }

    // --- recording, for the self-test

    fun startRecording() {
        synchronized(entries) { recording = LinkedHashMap() }
        changed()
    }

    /** What was sent since [startRecording], as packet name and origin (null: the game itself) to count. */
    fun stopRecording(): Map<Pair<String, String?>, Int> {
        val result = synchronized(entries) { recording.orEmpty().toMap().also { recording = null } }
        changed()
        return result
    }

    // --- helpers

    private fun add(packet: String, detail: String, origin: String?, masked: Boolean): Entry {
        val entry = Entry(System.currentTimeMillis(), packet, detail, origin, masked)
        synchronized(entries) {
            entries.addLast(entry)
            while (entries.size > KEPT) entries.removeFirst()
        }
        return entry
    }

    /** Prints [text] unless the same thing ([id]) was printed less than a second ago. */
    private fun print(id: String, text: String) {
        val now = System.currentTimeMillis()
        synchronized(entries) {
            if (now - (lastPrinted[id] ?: 0L) < 1000) return
            if (lastPrinted.size > KEPT) lastPrinted.clear()
            lastPrinted[id] = now
        }
        modMessage(text, PREFIX)
    }

    private inline fun String.ifNotEmpty(text: (String) -> String) = if (isEmpty()) "" else text(this)

    /** "ServerboundContainerClickPacket" → "ContainerClick", "ServerboundMovePlayerPacket.Pos" → "MovePlayer". */
    private fun nameOf(packet: Packet<*>): String {
        val type = packet.javaClass.name.substringAfterLast('.').split('$')
        return (type.firstOrNull { it.endsWith("Packet") } ?: type.last()).removePrefix("Serverbound").removeSuffix("Packet")
    }

    private fun detailOf(packet: Packet<*>): String = when (packet) {
        is ServerboundChatCommandPacket -> "/${packet.command()}"
        is ServerboundChatCommandSignedPacket -> "/${packet.command()}"
        is ServerboundChatPacket -> packet.message()
        is ServerboundContainerClickPacket -> "slot ${packet.slotNum()}, ${packet.containerInput().name.lowercase()}"
        else -> ""
    }

    private val walker: StackWalker = StackWalker.getInstance()

    /**
     * The SkyFart class that is sending right now, or null if the game does it by itself. Handlers in mixins are part
     * of the game's classes, so they do not count unless they call into a feature that then sends something.
     */
    @JvmStatic
    fun origin(): String? = walker.walk { frames ->
        val own = frames.map { it.className }.filter(::isOwn).toList()
        (own.firstOrNull { ".features." in it } ?: own.firstOrNull())?.substringAfterLast('.')?.substringBefore('$')
    }

    private fun isOwn(name: String): Boolean =
        (name.startsWith("com.skyfart.") && !name.startsWith("com.skyfart.dev.")) || name.startsWith("me.owdding.skyblockpv.")
}
