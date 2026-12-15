package com.skyfart.features.impl.chat

import com.mojang.brigadier.CommandDispatcher
import com.skyfart.clickgui.settings.RenderableSetting.Companion.withDependency
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.NameListSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.clickgui.settings.impl.SectionSetting
import com.skyfart.clickgui.settings.impl.SelectorSetting
import com.skyfart.clickgui.settings.impl.StringSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.PlayerNames
import com.skyfart.utils.PlayerNames.NAME
import com.skyfart.utils.PlayerNames.RANK
import com.skyfart.utils.ServerStats
import com.skyfart.utils.SuccessSound
import com.skyfart.utils.modMessage
import com.skyfart.utils.skyblock.DungeonStats
import com.skyfart.utils.skyblock.PartyTracker
import com.skyfart.utils.skyblock.SkyBlockLocation
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component

/**
 * `/ping`, `/tps` and `/fps` for yourself, and `!` triggers that others (or you) can write in party, guild or direct
 * messages and that your client answers.
 *
 * Adapted from Odin's ChatCommands (BSD-3-Clause, Copyright (c) 2025, odtheking): the channels, most trigger names,
 * the 8-ball answers and the end-of-run downtime reminder. SkyFart adds the client commands, the rate limits and
 * answer queue, the whitelist, `!pb`, `!cata`, `!pmute` and `!disband`. BloomModule and NwjnAddons were only read for
 * which commands party members use; no code or pattern of theirs is here.
 *
 * Whoever writes a trigger makes your client act, so: nothing a player writes is ever sent as a command except a
 * checked username, answers never start with `!` (two clients cannot set each other off), every player and every
 * trigger is rate limited, and kicking, muting, transferring and disbanding are for whitelisted players by default.
 *
 * Saved in `config/skyfart/chat_commands.json`.
 */
object ChatCommands : Module(
    name = "Chat Commands",
    category = Category.CHAT,
    description = "Adds /ping, /tps and /fps, and answers ! triggers such as !ping, !warp or !f7 in party, guild and direct messages.",
) {
    enum class Access { EVERYONE, WHITELIST_ONLY }

    private enum class Channel { PARTY, GUILD, DIRECT }

    init {
        +SectionSetting("Channels")
    }

    private val partyChat by BooleanSetting("Party Chat", true, desc = "Answers triggers written in party chat.")
    private val guildChat by BooleanSetting("Guild Chat", false, desc = "Answers triggers written in guild chat.")
    private val directMessages by BooleanSetting("Direct Messages", false, desc = "Answers triggers sent to you in direct messages.")

    init {
        +SectionSetting("Safety")
    }

    private val access by SelectorSetting("Respond To", Access.EVERYONE, desc = "Who can use your triggers. You always can.")
    private val controlNeedsWhitelist by BooleanSetting("Whitelist Party Control", true, desc = "Only whitelisted players (and you) can use !pt, !kick, !pmute and !disband, even when triggers are open to everyone.")
    private val cooldown by NumberSetting("Cooldown", 2.0, 1.5..10.0, 0.5, desc = "Wait before the same player, or the same trigger, is answered again.", unit = "s")
    val whitelist = +NameListSetting("Whitelist", "Players who may use whitelist-only triggers. Also /sf cmdwhitelist.")

    val whitelistOnly: Boolean get() = access == Access.WHITELIST_ONLY

    init {
        +SectionSetting("Client Commands")
    }

    private val pingCommand by BooleanSetting("/ping", true, desc = "/ping shows your ping in chat, only to you.")
    private val tpsCommand by BooleanSetting("/tps", true, desc = "/tps shows the server's TPS in chat, only to you.")
    private val fpsCommand by BooleanSetting("/fps", true, desc = "/fps shows your FPS in chat, only to you.")

    // --- triggers

    private class Call(val sender: String, val channel: Channel, val args: List<String>) {
        val text: String get() = args.joinToString(" ")

        /** The first argument as a party member's name, or null if it is not a username. */
        val player: String? get() = args.firstOrNull()?.takeIf(PlayerNames::isValid)?.let(PartyTracker::findMember)
    }

    /**
     * @property leader only acts in party chat, and only if you may be the party leader
     * @property control manages the party; whitelisted players only by default
     */
    private class Trigger(
        val names: List<String>,
        val shown: String,
        val on: BooleanSetting,
        val leader: Boolean,
        val control: Boolean,
        val partyOnly: Boolean,
        val run: (Call) -> Unit,
    )

    private val triggers = ArrayList<Trigger>()

    private fun trigger(
        vararg names: String, setting: String, desc: String, shown: String = "!${names[0]}",
        leader: Boolean = false, control: Boolean = false, partyOnly: Boolean = leader, run: (Call) -> Unit,
    ) {
        val on = settings[setting] as? BooleanSetting ?: +BooleanSetting(setting, true, desc = desc)
        triggers += Trigger(names.toList(), shown, on, leader, control, partyOnly, run)
    }

    private val FLOORS = listOf("ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN")
    private val TIERS = listOf("NORMAL", "HOT", "BURNING", "FIERY", "INFERNAL")

    private val ANSWERS = listOf(
        "It is certain", "It is decidedly so", "Without a doubt", "Yes definitely", "You may rely on it", "As I see it, yes",
        "Most likely", "Outlook good", "Yes", "Signs point to yes", "Reply hazy try again", "Ask again later",
        "Better not tell you now", "Cannot predict now", "Concentrate and ask again", "Don't count on it", "My reply is no",
        "My sources say no", "Outlook not so good", "Very doubtful",
    )

    init {
        +SectionSetting("Info Triggers")
        trigger("help", setting = "!help", desc = "Lists the triggers that are on.") { call ->
            val usable = triggers.filter { it.on.value && it.names[0] != "help" && (call.channel == Channel.PARTY || !it.partyOnly) }
            reply(call, "Commands: " + usable.map { it.shown }.distinct().joinToString(" "))
        }
        trigger("ping", setting = "!ping", desc = "Answers with your ping.") { call ->
            ServerStats.measurePing { ping -> reply(call, if (ping == null) "Ping: unknown" else "Ping: ${ping}ms") }
        }
        trigger("tps", setting = "!tps", desc = "Answers with the server's TPS.") { reply(it, "TPS: ${tpsText()}") }
        trigger("coords", "co", setting = "!coords", desc = "Answers with your position and SkyBlock zone.") { call ->
            val pos = mc.player?.blockPosition() ?: return@trigger
            reply(call, "x: ${pos.x}, y: ${pos.y}, z: ${pos.z}" + (SkyBlockLocation.zone?.let { " | $it" } ?: ""))
        }
        trigger("pb", "pr", setting = "!pb", desc = "Answers with your best time on your highest dungeon floor, or a player's: !pb <name>. Needs a Hypixel API key.") { call ->
            stats(call) { "${it.name}'s PB: ${it.best ?: "no completed floor"}" }
        }
        trigger("cata", setting = "!cata", desc = "Answers with your Catacombs and class levels, secrets and PB, or a player's: !cata <name>. Needs a Hypixel API key.") { call ->
            stats(call) { stats ->
                val classes = stats.classes.entries.joinToString(" ") { (name, level) -> "${name[0].uppercaseChar()}${level.toInt()}" }
                "${stats.name}: Cata %.1f | $classes | Secrets %,d | PB ${stats.best ?: "none"}".format(stats.level, stats.secrets)
            }
        }
    }

    private val apiKey by StringSetting("Hypixel API Key", "", 64, desc = "For !pb and !cata. Create one on developer.hypixel.net. Keep it private: it is only sent to Hypixel, and saved in chat_commands.json.", placeholder = "API key")
        .withDependency { settings["!pb"]?.value == true || settings["!cata"]?.value == true }

    init {
        +SectionSetting("Party Triggers")
        trigger("warp", "w", setting = "!warp", desc = "Warps the party (/party warp).", leader = true) { command("party warp") }
        trigger("allinv", "allinvite", setting = "!allinv", desc = "Toggles All Invite (/party settings allinvite).", leader = true) { command("party settings allinvite") }
        trigger("inv", "invite", setting = "!inv", desc = "Invites a player: !inv <name>. In guild and direct messages, !inv alone invites the sender.", shown = "!inv") { call ->
            val name = call.args.firstOrNull() ?: call.sender.takeIf { call.channel != Channel.PARTY } ?: return@trigger
            if (PlayerNames.isValid(name) && !isSelf(name)) command("party invite $name")
        }
        trigger("pt", "ptme", "transfer", setting = "!pt", desc = "Transfers the party to the sender (/party transfer), or to a player: !pt <name>.", leader = true, control = true) { call ->
            val name = if (call.args.isEmpty()) call.sender else call.player ?: return@trigger
            if (!isSelf(name)) command("party transfer $name")
        }
        trigger("kick", setting = "!kick", desc = "Kicks a player: !kick <name>.", leader = true, control = true) { call ->
            call.player?.takeUnless(::isSelf)?.let { command("party kick $it") }
        }
        trigger("pmute", "mute", setting = "!pmute", desc = "Mutes or unmutes party chat (/party mute).", leader = true, control = true) { command("party mute") }
        trigger("disband", setting = "!disband", desc = "Disbands the party (/party disband).", leader = true, control = true) { command("party disband") }
        FLOORS.forEachIndexed { index, floor ->
            trigger("f${index + 1}", setting = "!f1 - !f7", desc = "Joins a Catacombs floor (/joininstance).", shown = "!f1-7", leader = true) { command("joininstance CATACOMBS_FLOOR_$floor") }
        }
        FLOORS.forEachIndexed { index, floor ->
            trigger("m${index + 1}", setting = "!m1 - !m7", desc = "Joins a Master Mode floor (/joininstance).", shown = "!m1-7", leader = true) { command("joininstance MASTER_CATACOMBS_FLOOR_$floor") }
        }
        TIERS.forEachIndexed { index, tier ->
            trigger("t${index + 1}", setting = "!t1 - !t5", desc = "Joins a Kuudra tier (/joininstance).", shown = "!t1-5", leader = true) { command("joininstance KUUDRA_$tier") }
        }
        trigger("dt", "downtime", setting = "!dt", desc = "Announces that a player needs downtime (!dt <reason>) and reminds you when the run ends.", partyOnly = true, run = ::downtime)

        +SectionSetting("Fun Triggers")
        trigger("cf", "coinflip", setting = "!cf", desc = "Flips a coin.") { reply(it, if ((0..1).random() == 0) "Heads" else "Tails") }
        trigger("dice", setting = "!dice", desc = "Rolls a die.") { reply(it, "Rolled a ${(1..6).random()}") }
        trigger("8ball", setting = "!8ball", desc = "Answers a question.") { reply(it, ANSWERS.random()) }

        ClientReceiveMessageEvents.GAME.register { message, overlay -> if (!overlay && enabled) onChat(message.string) }
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            mc.execute {
                outgoing.clear()
                downtimes.clear()
                remindAt = 0L
            }
        }
    }

    // --- reading chat

    /** `Party > [MVP+] Name: !x`, `Guild > [VIP] Name [GM]: !x`, `From [MVP] Name: !x`; game mode emblems may follow the name. */
    private val line = Regex("^(?:(Party|Guild) > |From )$RANK$NAME(?: [^\\w\\s\\[:]{1,3})?(?: \\[[^\\]]*])?: !(\\S.*)$")

    private val lastByPlayer = HashMap<String, Long>()
    private val lastByTrigger = HashMap<Trigger, Long>()

    private fun onChat(raw: String) {
        val message = ChatFormatting.stripFormatting(raw)?.trim() ?: return
        if (message == "> EXTRA STATS <" || message.startsWith("[NPC] Elle: Good job everyone")) return runEnded()
        val match = line.find(message) ?: return
        val channel = when (match.groupValues[1]) {
            "Party" -> Channel.PARTY
            "Guild" -> Channel.GUILD
            else -> Channel.DIRECT
        }
        val listening = when (channel) {
            Channel.PARTY -> partyChat
            Channel.GUILD -> guildChat
            Channel.DIRECT -> directMessages
        }
        if (!listening) return

        val sender = match.groupValues[2]
        val words = match.groupValues[3].trim().split(Regex("\\s+"))
        val name = words[0].lowercase()
        val trigger = triggers.firstOrNull { name in it.names } ?: return
        if (!trigger.on.value || (trigger.partyOnly && channel != Channel.PARTY) || !allowed(sender, trigger)) return
        if (trigger.leader && !PartyTracker.mayLead) return

        val now = System.currentTimeMillis()
        val wait = (cooldown * 1000).toLong()
        if (now - (lastByPlayer[sender.lowercase()] ?: 0L) < wait || now - (lastByTrigger[trigger] ?: 0L) < wait) return
        if (lastByPlayer.size > 500) lastByPlayer.clear()
        lastByPlayer[sender.lowercase()] = now
        lastByTrigger[trigger] = now
        trigger.run(Call(sender, channel, words.drop(1)))
    }

    private fun allowed(sender: String, trigger: Trigger): Boolean = when {
        isSelf(sender) || sender in whitelist -> true
        access == Access.WHITELIST_ONLY -> false
        else -> !(trigger.control && controlNeedsWhitelist)
    }

    private fun isSelf(name: String): Boolean = name.equals(mc.user.name, ignoreCase = true)

    // --- answering

    /** Commands waiting to be sent, one at a time so Hypixel's chat limit is not hit. */
    private val outgoing = ArrayDeque<String>()
    private var nextSend = 0L
    private const val SEND_GAP_MS = 700L
    private const val FIRST_DELAY_MS = 300L
    private const val MAX_QUEUED = 5

    private fun command(command: String) {
        if (outgoing.size >= MAX_QUEUED) return
        if (outgoing.isEmpty()) nextSend = maxOf(nextSend, System.currentTimeMillis() + FIRST_DELAY_MS)
        outgoing += command
    }

    private fun reply(call: Call, text: String) {
        val prefix = when (call.channel) {
            Channel.PARTY -> "pc"
            Channel.GUILD -> "gc"
            Channel.DIRECT -> "msg ${call.sender}"
        }
        command("$prefix $text".take(250))
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        if (remindAt != 0L && now >= remindAt) remind()
        if (outgoing.isEmpty() || now < nextSend) return
        val connection = mc.player?.connection ?: return outgoing.clear()
        nextSend = now + SEND_GAP_MS
        connection.sendCommand(outgoing.removeFirst())
    }

    private fun stats(call: Call, format: (DungeonStats.Stats) -> String) {
        val name = if (call.args.isEmpty()) mc.user.name else call.player ?: return
        DungeonStats.request(name, apiKey) { stats, problem ->
            if (stats != null) reply(call, format(stats)) else modMessage("§7$problem")
        }
    }

    // --- downtime

    /** Who asked for downtime this run, and why. */
    private val downtimes = LinkedHashMap<String, String>()
    private var remindAt = 0L

    private fun downtime(call: Call) {
        val reason = call.text.filterNot { it == '§' }.take(60).ifBlank { "no reason given" }
        downtimes[call.sender] = reason
        reply(call, "Downtime noted for ${call.sender}: $reason")
        title("DOWNTIME", "${call.sender}: $reason")
        modMessage("§f${call.sender}§7 needs downtime: §f$reason§7. You will be reminded when the run ends.")
    }

    private fun runEnded() {
        if (downtimes.isNotEmpty()) remindAt = System.currentTimeMillis() + 1500
    }

    private fun remind() {
        remindAt = 0L
        title("DOWNTIME", downtimes.keys.joinToString(", "))
        modMessage("Downtime requested:")
        downtimes.forEach { (player, reason) -> modMessage(" §f$player§7: $reason") }
        downtimes.clear()
        SuccessSound.play()
    }

    private fun title(title: String, subtitle: String) {
        val hud = mc.gui.hud
        hud.setTimes(2, 50, 8)
        hud.setTitle(Component.literal(title).withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
        hud.setSubtitle(Component.literal(subtitle).withStyle(ChatFormatting.WHITE))
    }

    // --- /ping, /tps, /fps

    private fun tpsText(): String = ServerStats.tps?.let { "%.1f".format(it) } ?: "still measuring"

    /** While a command is off it is unknown to the client, so it goes to the server as usual. */
    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        fun add(name: String, on: () -> Boolean, run: () -> Unit) {
            dispatcher.register(literal(name).requires { enabled && on() }.executes {
                run()
                1
            })
        }
        add("ping", { pingCommand }) { ServerStats.measurePing { modMessage(if (it == null) "§7Ping is not known yet." else "§7Ping: §f$it ms") } }
        add("tps", { tpsCommand }) { modMessage("§7TPS: §f${tpsText()}") }
        add("fps", { fpsCommand }) { modMessage("§7FPS: §f${mc.fps}") }
    }
}
