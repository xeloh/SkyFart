package com.skyfart.dev

import com.google.gson.Gson
import com.mojang.authlib.GameProfile
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.utils.modMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.fabricmc.fabric.api.entity.FakePlayer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.player.RemotePlayer
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.common.ClientboundPingPacket
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Difficulty
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.ScoreHolder
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import java.util.UUID

/**
 * Pretended runs of F4/M4, F6/M6, F7/M7 and Kuudra T5, and three F7 devices to practice ([SimulatorDevices]), for a
 * singleplayer world (`/sf dev sim`). The world's own server
 * plays Hypixel: it sends the sidebar, the tab list, the chat lines, the mobs and the blocks of every phase, so the
 * features read them the same way as in a real run. The phases are in [SimulatorRuns].
 *
 * Everything happens at the real coordinates, on flat test floors or, if there is a file for it, on your own copy of the
 * map ([Schematics]). Stopping puts back every block, your position, your game mode and the pretended location.
 *
 * Nothing here runs on a server: [onServer] needs the singleplayer one.
 */
object Simulator {

    enum class Run(val id: String, val location: DevTools.Location) {
        F4("f4", DevTools.Location.F4), F6("f6", DevTools.Location.F6), F7("f7", DevTools.Location.F7), T5("t5", DevTools.Location.T5),
        M4("m4", DevTools.Location.M4), M6("m6", DevTools.Location.M6), M7("m7", DevTools.Location.M7),
        DEVICES("devices", DevTools.Location.F7);

        val label get() = if (this == DEVICES) "Devices" else location.label
    }

    /** One part of a run. It begins with you at [at] (null: where you are), and the next one follows after [seconds]. */
    internal class Phase(val name: String, val seconds: Int, val at: Vec3?, val yaw: Float, val cleared: Int, val begin: () -> Unit)

    /** What was changed on the player, to be undone by [stop]. */
    private class Session(val player: UUID, val level: ServerLevel, val position: Vec3, val yaw: Float, val pitch: Float, val mode: GameType, val location: DevTools.Location)

    private class Later(var ticks: Int, val run: () -> Unit)

    internal const val TAG = "skyfart_sim"
    private const val SIDEBAR = "SBScoreboard"
    private const val SETTLE_TICKS = 15
    private const val PREFIX = "§f[SkyFart Sim] §7"
    private val gson = Gson()

    /** The run that is on. */
    @Volatile var run: Run? = null
        private set
    @Volatile private var phases: List<Phase> = emptyList()
    @Volatile private var index = -1
    @Volatile private var ticksLeft = 0
    @Volatile private var preparing = false
    @Volatile private var session: Session? = null

    /** The world that was told about the blocks. */
    private var agreed: MinecraftServer? = null

    private val later = ArrayList<Later>()
    private var ticks = 0
    private var started = 0

    /** Whether there is anything to clean up. */
    val active: Boolean get() = session != null

    /** One line for the menu. */
    val status: String
        get() {
            val run = run ?: return if (active) "§7alert test, not cleaned up" else "§8no run"
            val phase = phases.getOrNull(index)
            return when {
                preparing -> "§f${run.label} §7building..."
                phase == null -> "§f${run.label} §7done"
                else -> "§f${phase.name} §8${index + 1}/${phases.size} §7${ticksLeft / 20}s"
            }
        }

    /** The phase that is on, for the self-test. */
    internal val phaseName: String? get() = if (preparing) null else phases.getOrNull(index)?.name

    internal fun init() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        // Before the world and the player are saved.
        ServerLifecycleEvents.SERVER_STOPPING.register { server ->
            clean(server, now = true)
            Arena.restore(now = true)
            later.clear()
            agreed = null
        }
        TestItems.init()
        SimulatorDevices.init()
    }

    // --- from the menu and the commands, on the client

    /** Runs [action] on the singleplayer server, or says why not. */
    internal fun onServer(action: (ServerPlayer) -> Unit) {
        val server = mc.singleplayerServer
        val uuid = mc.player?.uuid
        if (server == null || uuid == null) return modMessage("§7This only works in a singleplayer world.")
        if (mc.level?.dimension() != Level.OVERWORLD) return modMessage("§7This only works in the Overworld.")
        server.execute {
            val player = server.playerList.getPlayer(uuid) ?: return@execute
            runCatching { action(player) }.onFailure { failed("The simulator failed", it) }
        }
    }

    private val playable get() = mc.singleplayerServer != null && mc.level?.dimension() == Level.OVERWORLD

    /** Starts [next]. The first time in a world it only says what will happen, unless [sure]. */
    fun start(next: Run, sure: Boolean = false) {
        val server = mc.singleplayerServer
        if (!playable) return onServer {}
        if (agreed !== server && !sure) {
            agreed = server
            return modMessage("§eThe simulator moves you and places blocks and mobs up to 200 blocks around §f0 0§e. §fStop§e puts everything back, but use a test world to be safe. Start it again to go on.")
        }
        agreed = server
        val before = session?.location ?: DevTools.picked
        DevTools.picked = next.location
        onServer { player -> begin(player, next, before) }
    }

    fun next() {
        if (run == null) return modMessage("§7No run is on.")
        onServer { if (!preparing) advance() }
    }

    fun stop() {
        if (!active) return modMessage("§7No run is on.")
        onServer { player ->
            clean(player.level().server, now = false)
            mc.execute { modMessage("Stopped. The blocks, your position and your game mode are back.") }
        }
    }

    /**
     * Runs [action] for a test alert: at [location] if its module works only there, with you at [at] if it matters where
     * you are. A run that is on goes on.
     */
    internal fun alert(location: DevTools.Location?, at: Vec3?, action: () -> Unit) {
        if (!playable) return onServer {}
        val before = session?.location ?: DevTools.picked
        if (location != null) DevTools.picked = location
        onServer { player ->
            if (location != null || at != null) enter(player, before)
            at?.let { visit(it) }
            later(if (at != null || location != null) SETTLE_TICKS else 1, action)
        }
    }

    // --- on the server

    /** Remembers the player as they are, once. */
    private fun enter(player: ServerPlayer, location: DevTools.Location): Session {
        session?.let { return it }
        return Session(player.uuid, player.level(), player.position(), player.yRot, player.xRot, player.gameMode(), location).also {
            session = it
            player.setGameMode(GameType.CREATIVE)
        }
    }

    private fun begin(player: ServerPlayer, next: Run, before: DevTools.Location) {
        val session = enter(player, before)
        reset(player)
        Arena.restore(now = false)
        run = next
        phases = emptyList()
        index = -1
        preparing = true
        if (session.level.difficulty == Difficulty.PEACEFUL) mc.execute { modMessage("§eThis world is on Peaceful, so the bosses and other monsters cannot appear.") }

        val script = SimulatorRuns.of(next)
        val file = Schematics.find(script.files)
        if (file == null) {
            script.floors(session.level)
            return ready(script)
        }
        mc.execute { modMessage("Reading §f${file.name}§7...") }
        SkyFart.scope.launch(Dispatchers.IO) {
            val blueprint = runCatching { Schematics.read(file, script.center) }
            session.level.server.execute {
                if (run != next || Simulator.session !== session || !preparing) return@execute
                blueprint.onSuccess { it.place(session.level) }.onFailure {
                    failed("${file.name} could not be read, so this uses the flat floors", it)
                    script.floors(session.level)
                }
                ready(script)
            }
        }
    }

    /** A line of `/party list`, colored: the SkyBlock API reads the color of each dot (green: online) and fails without one. */
    private fun partyLine(title: String, names: List<String>) {
        val line = Component.literal(title).withStyle(ChatFormatting.YELLOW)
        for (name in names) {
            line.append(Component.literal("[MVP+] $name").withStyle(ChatFormatting.AQUA))
            line.append(Component.literal(" ● ").withStyle(ChatFormatting.GREEN))
        }
        player.sendSystemMessage(line)
    }

    /** The first phase begins when the arena is there. */
    private fun ready(script: SimulatorRuns.Script) {
        phases = script.phases
        fun check() {
            if (Arena.busy) return later(1, ::check)
            preparing = false
            started = ticks
            // You lead a party with the players of the tab list.
            if (run != Run.DEVICES) {
                partyLine("Party Leader: ", listOf(selfName))
                partyLine("Party Members: ", party.map { it.first })
            }
            advance()
        }
        later(1, ::check)
    }

    private fun tick(server: MinecraftServer) {
        ticks++
        runCatching {
            Arena.tick()
            // Hypixel pings every tick, and the tick timers count that. The answer goes to this world only, which ignores it.
            if (active) server.playerList.players.firstOrNull { it.uuid == session?.player }?.connection?.send(ClientboundPingPacket(ticks or 1 shl 30))
            val due = later.filter { --it.ticks <= 0 }
            later.removeAll(due.toSet())
            due.forEach { it.run() }
            if (run == null || preparing || index !in phases.indices) return
            if (ticks % 20 == 0) clock()
            if (--ticksLeft <= 0) advance()
        }.onFailure {
            failed("The simulator stopped", it)
            later.clear()
            clean(server, now = false)
        }
    }

    private fun advance() {
        if (index >= phases.size) return
        later.clear()
        index++
        val phase = phases.getOrNull(index) ?: return finish()
        ticksLeft = phase.seconds * 20
        removeEntities(level)
        phase.at?.let { visit(it, phase.yaw) }
        sidebar(phase.cleared)
        // The chunks and the new place reach the client first.
        later(if (phase.at == null) 1 else SETTLE_TICKS, phase.begin)
        val number = index + 1
        val count = phases.size
        mc.execute { modMessage("§f${phase.name} §8$number/$count", PREFIX) }
    }

    private fun finish() = mc.execute { modMessage("The run is over. §fStop§7 in /sf dev (or §f/sf dev sim stop§7) puts everything back.", PREFIX) }

    private fun clean(server: MinecraftServer, now: Boolean) {
        val session = session ?: return
        val player = server.playerList.getPlayer(session.player)
        if (player != null) {
            reset(player)
            if (run != null && run != Run.DEVICES) say("You left the party.")
        }
        this.session = null
        run = null
        phases = emptyList()
        index = -1
        preparing = false
        removeEntities(session.level)
        Arena.restore(now)
        if (player != null) {
            TestItems.clearLastSlot(player)
            player.teleportTo(session.level, session.position.x, session.position.y, session.position.z, emptySet(), session.yaw, session.pitch, true)
            player.setGameMode(session.mode)
        }
        mc.execute { DevTools.picked = session.location }
    }

    /** The mobs, the sidebar and the tab list start over. */
    private fun reset(player: ServerPlayer) {
        later.clear()
        removeEntities(player.level())
        removeSidebar(player)
        removeTab(player)
    }

    private fun failed(text: String, problem: Throwable) {
        SkyFart.logger.error(text, problem)
        mc.execute { modMessage("§c$text: §7${problem.message ?: problem.javaClass.simpleName}") }
    }

    // --- what the phases and alerts are made of, all on the server

    internal val player: ServerPlayer
        get() {
            val players = checkNotNull(mc.singleplayerServer).playerList
            return checkNotNull(session?.let { players.getPlayer(it.player) } ?: players.players.firstOrNull()) { "no player" }
        }
    internal val level: ServerLevel get() = session?.level ?: player.level()
    internal val selfName: String get() = player.gameProfile.name

    internal fun later(ticks: Int, run: () -> Unit) {
        later += Later(ticks, run)
    }

    /** Chat lines, as the server says them. */
    internal fun say(vararg lines: String) = lines.forEach { player.sendSystemMessage(Component.literal(it)) }

    internal fun command(command: String) {
        val server = mc.singleplayerServer ?: return
        server.commands.performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command)
    }

    /** [nbt] without the braces. [name] shows above it. */
    internal fun summon(type: String, at: Vec3, nbt: String = "", name: String? = null, tag: String? = null) {
        val parts = listOfNotNull(
            "Tags:[${listOfNotNull(TAG, tag).joinToString(",") { "\"$it\"" }}]", "PersistenceRequired:1b", "DeathLootTable:\"minecraft:empty\"",
            name?.let { "CustomName:${gson.toJson(it)},CustomNameVisible:1b" }, nbt.ifEmpty { null },
        )
        command("summon minecraft:$type ${at.x} ${at.y} ${at.z} {${parts.joinToString(",")}}")
    }

    internal fun mob(type: String, at: Vec3, nbt: String = "", name: String? = null, tag: String? = null) =
        summon(type, at, "NoAI:1b,NoGravity:1b,Silent:1b,Invulnerable:1b" + if (nbt.isEmpty()) "" else ",$nbt", name, tag)

    /** One of the invisible armor stands Hypixel writes names with. */
    internal fun stand(name: String, at: Vec3, tag: String? = null) = summon("armor_stand", at, "Invisible:1b,Marker:1b,NoGravity:1b", name, tag)

    /** A floating label on the test floors. */
    internal fun label(text: String, at: Vec3) =
        command("summon minecraft:text_display ${at.x} ${at.y} ${at.z} {Tags:[\"$TAG\"],billboard:\"center\",text:${gson.toJson(text)}}")

    internal fun rename(tag: String, name: String) {
        find(tag)?.customName = Component.literal(name)
    }

    internal fun find(tag: String): Entity? = level.allEntities.firstOrNull { tag in it.entityTags() }

    internal fun remove(tag: String) = level.allEntities.filter { tag in it.entityTags() }.forEach { it.discard() }

    private fun removeEntities(level: ServerLevel) {
        level.allEntities.filter { TAG in it.entityTags() }.forEach { it.discard() }
        removeGuests()
    }

    /** Health beyond the 1024 a mob can have here, sent as Hypixel does. 9 is the health in every living entity. */
    internal fun health(tag: String, health: Float) {
        val entity = find(tag) ?: return
        player.connection.send(ClientboundSetEntityDataPacket(entity.id, listOf(SynchedEntityData.DataValue(9, EntityDataSerializers.FLOAT, health))))
    }

    internal fun block(x: Int, y: Int, z: Int, state: BlockState) = Arena.set(level, BlockPos(x, y, z), state)

    /** Moves the player, with something to stand on. */
    private fun visit(at: Vec3, yaw: Float = player.yRot) {
        Arena.ground(level, BlockPos.containing(at))
        player.teleportTo(level, at.x, at.y, at.z, emptySet(), yaw, 0f, true)
    }

    // --- other players: on the client only, the server knows none

    private const val FIRST_GUEST = -99_000
    private val guests = ArrayList<Int>()

    internal fun guest(name: String, at: Vec3) = mc.execute {
        val level = mc.level ?: return@execute
        val guest = RemotePlayer(level, GameProfile(guestId(name), name))
        guest.id = FIRST_GUEST - guests.size
        guest.snapTo(at.x, at.y, at.z, 0f, 0f)
        guests += guest.id
        level.addEntity(guest)
    }

    private fun removeGuests() = mc.execute {
        guests.forEach { mc.level?.removeEntity(it, Entity.RemovalReason.DISCARDED) }
        guests.clear()
    }

    /** Real players have version 4 ids. */
    private fun guestId(name: String): UUID {
        val hash = name.hashCode().toLong() and 0xFFFFFFFFL
        return UUID((hash shl 32) or 0x4000L, Long.MIN_VALUE or hash)
    }

    // --- sidebar

    private val lines = ArrayList<String>()

    /** The objective the world itself showed before. */
    private var replaced: Objective? = null

    private fun sidebar(cleared: Int) {
        val run = run ?: return
        val kuudra = run == Run.T5
        lines.clear()
        lines += "§701/01/26 §8m1SIM"
        lines += if (kuudra) " §7⏣ §cKuudra's Hollow §8(T5)" else " §7⏣ §cThe Catacombs §7(${run.location.label})"
        if (!kuudra) lines += "§fCleared: §a$cleared% §8(180)"
        lines += "§fTime Elapsed: §a${time()}"

        val scoreboard = level.server.scoreboard
        val objective = scoreboard.getObjective(SIDEBAR) ?: run {
            replaced = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR)
            scoreboard.addObjective(SIDEBAR, ObjectiveCriteria.DUMMY, Component.literal("§e§lSKYBLOCK"), ObjectiveCriteria.RenderType.INTEGER, false, null)
                .also { scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, it) }
        }
        lines.forEachIndexed { index, line ->
            val holder = "§$index§r"
            val team = scoreboard.getPlayerTeam("$TAG$index") ?: scoreboard.addPlayerTeam("$TAG$index")
            team.setPlayerPrefix(Component.literal(line))
            scoreboard.addPlayerToTeam(holder, team)
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(holder), objective).set(lines.size - index)
        }
        tab(player, kuudra, cleared)
    }

    private fun time(): String {
        val seconds = (ticks - started) / 20
        return "%02dm %02ds".format(seconds / 60, seconds % 60)
    }

    private fun clock() {
        level.server.scoreboard.getPlayerTeam("$TAG${lines.lastIndex}")?.setPlayerPrefix(Component.literal("§fTime Elapsed: §a${time()}"))
        sendTab(player)
    }

    private fun removeSidebar(player: ServerPlayer) {
        val scoreboard = player.level().server.scoreboard
        scoreboard.getObjective(SIDEBAR)?.let { scoreboard.removeObjective(it) }
        scoreboard.playerTeams.filter { it.name.startsWith(TAG) }.forEach { scoreboard.removePlayerTeam(it) }
        replaced?.takeIf { scoreboard.getObjective(it.name) === it }?.let { scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, it) }
        replaced = null
        lines.clear()
    }

    // --- tab list

    /** A line of the tab list. Hypixel writes them as players too. */
    private class TabLine(level: ServerLevel, profile: GameProfile, private val text: Component) : FakePlayer(level, profile) {
        override fun getTabListDisplayName(): Component = text
    }

    internal val party = listOf("SimHealer" to "Healer", "SimTank" to "Tank", "SimArcher" to "Archer", "SimBerserk" to "Berserk")
    private var tabLines: List<TabLine> = emptyList()

    private fun tab(player: ServerPlayer, kuudra: Boolean, cleared: Int) {
        val rooms = cleared * 36 / 100
        val names = party.map { (name, clazz) -> name to "[50] $name ($clazz L)" }
        val text = if (kuudra) listOf("Area: Kuudra", "Server: m1SIM") else listOf(
            "[50] ${player.gameProfile.name} (Mage L)", "Dungeon: Catacombs", "Team Deaths: 0", " Opened Rooms: $rooms", " Completed Rooms: $rooms",
            " Secrets Found: ${cleared * 60 / 100}", " Secrets Found: $cleared.0%", " Crypts: ${cleared * 5 / 100}", " Time: ${time()}",
            "Puzzles: (2)", " Three Weirdos: [${if (cleared > 50) "✔" else "✦"}]", " Blaze: [✦]",
        )
        val entries = names + text.mapIndexed { index, line -> "!sim%02d".format(index) to line }
        val players = entries.map { (name, line) -> TabLine(player.level(), GameProfile(guestId(name), name), Component.literal(line)) }
        removeTab(player)
        tabLines = players
        sendTab(player)
    }

    private fun removeTab(player: ServerPlayer) {
        if (tabLines.isNotEmpty()) player.connection.send(ClientboundPlayerInfoRemovePacket(tabLines.map { it.uuid }))
        tabLines = emptyList()
    }

    /** Sent every second, like on Hypixel: the party is only recognized once its names are already in the list. */
    private fun sendTab(player: ServerPlayer) {
        if (tabLines.isNotEmpty()) player.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(tabLines))
    }
}
