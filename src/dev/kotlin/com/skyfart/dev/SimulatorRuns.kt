package com.skyfart.dev

import com.skyfart.dev.Simulator.Phase
import com.skyfart.dev.Simulator.block
import com.skyfart.dev.Simulator.guest
import com.skyfart.dev.Simulator.health
import com.skyfart.dev.Simulator.label
import com.skyfart.dev.Simulator.later
import com.skyfart.dev.Simulator.mob
import com.skyfart.dev.Simulator.rename
import com.skyfart.dev.Simulator.say
import com.skyfart.dev.Simulator.selfName
import com.skyfart.dev.Simulator.stand
import com.skyfart.dev.Simulator.summon
import com.skyfart.features.impl.dungeon.boss.SpiritBear
import com.skyfart.features.impl.dungeon.boss.WitherDragonsEnum
import com.skyfart.utils.skyblock.Supply
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.Vec3

/**
 * The phases of the [Simulator]'s runs: where they are, how long they take, and the chat lines, mobs and blocks of each.
 * The chat lines are the ones the features wait for.
 */
internal object SimulatorRuns {

    /** [files]: words a map file can have in its name. [center]: the middle of the map, for files that do not say where they belong. */
    class Script(val files: List<String>, val center: BlockPos, val floors: (ServerLevel) -> Unit, val phases: List<Phase>)

    fun of(run: Simulator.Run): Script = when (run) {
        Simulator.Run.F4, Simulator.Run.M4 -> thorn(run)
        Simulator.Run.F6, Simulator.Run.M6 -> sadan(run)
        Simulator.Run.F7, Simulator.Run.M7 -> necron(run)
        Simulator.Run.T5 -> kuudra()
        Simulator.Run.DEVICES -> SimulatorDevices.script
    }

    private fun MutableList<Phase>.phase(name: String, seconds: Int, at: Vec3? = null, yaw: Float = 0f, cleared: Int = 100, begin: () -> Unit) {
        this += Phase(name, seconds, at, yaw, cleared, begin)
    }

    private fun at(x: Number, y: Number, z: Number) = Vec3(x.toDouble(), y.toDouble(), z.toDouble())
    private fun place(x: Int, y: Int, z: Int, block: Block) = block(x, y, z, block.defaultBlockState())

    // --- dungeons

    /** A place in the dungeon before the boss. */
    val CLEAR = at(-100, 80, -100)

    /** In Maxor's and in the dragons' room. */
    val MAXOR = at(73, 224, 30)
    val DRAGONS = at(54, 6, 60)

    private fun clearFloor(level: ServerLevel) = Arena.floor(level, -112..-88, 79, -112..-84, 6)

    /** What every floor begins with. */
    private fun MutableList<Phase>.clear(run: Simulator.Run) {
        phase("Clear", 10, CLEAR, cleared = 47) {
            say("Starting in 1 second.", "[NPC] Mort: Here, I found this map when I first entered the dungeon.")
            label("§fStarred mobs, a key and secrets", at(-100, 83.5, -92))
            for ((index, name) in listOf("✯ Skeleton Master 1.2M❤", "✯ Zombie Commander 2.4M❤", "✯ Shadow Assassin 3.6M❤").withIndex()) {
                val position = at(-104 + index * 4, 80, -92)
                mob(if (index == 0) "skeleton" else "zombie", position)
                stand(name, position.add(0.0, 2.1, 0.0))
            }
            stand("Wither Key", at(-96, 80, -96))
            place(-106, 80, -96, Blocks.CHEST)
            place(-108, 80, -96, Blocks.LEVER)
            if (run != Simulator.Run.F4 && run != Simulator.Run.M4) {
                place(-104, 80, -96, Blocks.TRAPPED_CHEST)
                label("§cMimic chest", at(-103.5, 81.6, -95.5))
            }
            Simulator.party.forEachIndexed { index, (name, _) -> guest(name, at(-103 + index * 2, 80, -104)) }
        }
        phase("Blood", 8, cleared = 82) {
            say("[BOSS] The Watcher: Things feel a little more roomy now, eh?", "[BOSS] The Watcher: Let's see how you can handle this.")
            for (index in 0..2) mob("zombie", at(-104 + index * 4, 80, -90), "equipment:{head:{id:\"minecraft:player_head\",count:1}}")
        }
        phase("Portal", 4) { say("[BOSS] The Watcher: You have proven yourself. You may pass.") }
    }

    /** A second after the last words, so that the last split has a time. What features that wait for the end of a run look for. */
    private fun defeated(boss: String) = later(20) { say("                          ☠ Defeated $boss in 02m 10s", "                             > EXTRA STATS <") }

    private fun thorn(run: Simulator.Run) = Script(listOf("f4", "m4", "thorn"), BlockPos(5, 80, 5), { level ->
        clearFloor(level)
        Arena.floor(level, -30..40, 68, -30..40, 14)
    }, buildList {
        clear(run)
        phase("Thorn", 36, at(5, 69, -10)) {
            say("[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!")
            mob("ghast", at(5, 78, 20), name = "§c§lThorn")
            // The ring counts the killed spirits; when its last lamp lights up the bear is on its way.
            val ring = SpiritBear.ring(run == Simulator.Run.M4)
            for (pos in ring) place(pos.x, pos.y, pos.z, Blocks.COAL_BLOCK)
            ring.forEachIndexed { index, pos -> later(40 + index * 10) { place(pos.x, pos.y, pos.z, Blocks.SEA_LANTERN) } }
            val bear = 40 + ring.lastIndex * 10 + 68
            later(bear) { guest("Spirit Bear", at(7, 69, 20)) }
            later(bear + 80) { summon("armor_stand", at(5, 69, 5), "Invisible:1b,NoGravity:1b,equipment:{mainhand:{id:\"minecraft:bow\",count:1}}") }
        }
        phase("Cleared", 5) { defeated("Thorn") }
    })

    private fun sadan(run: Simulator.Run) = Script(listOf("f6", "m6", "sadan"), BlockPos(-8, 80, 66), { level ->
        clearFloor(level)
        Arena.floor(level, -32..16, 68, 38..96, 14)
    }, buildList {
        clear(run)
        phase("Terracottas", 20, at(-8, 69, 48)) {
            say("[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!")
            // A dead terracotta leaves a flower pot, and comes back later.
            for (index in 0 until 8) {
                val x = -22 + index * 4
                mob("zombie", at(x + 0.5, 69, 60.5), "equipment:{head:{id:\"minecraft:player_head\",count:1}}", "§cTerracotta", "skyfart_terracotta$index")
                later(30 + index * 25) {
                    Simulator.remove("skyfart_terracotta$index")
                    place(x, 69, 60, Blocks.FLOWER_POT)
                }
            }
        }
        phase("Giants", 14) {
            say("[BOSS] Sadan: ENOUGH!")
            for ((index, name) in listOf("§3§lL.A.S.R.", "§c§lBigfoot", "§d§lJolly Pink Giant", "§b§lThe Diamond Giant").withIndex()) mob("giant", at(-26 + index * 12, 69, 72), name = name)
        }
        phase("Sadan", 8) { mob("giant", at(-8, 69, 76), name = "§4§lSadan") }
        phase("Cleared", 5) {
            say("[BOSS] Sadan: You did it. I understand now, you have earned my respect.")
            defeated("Sadan")
        }
    })

    private val relics = listOf("Green" to at(20.5, 6, 94.5), "Purple" to at(56.5, 8, 132.5), "Blue" to at(91.5, 6, 94.5), "Orange" to at(90.5, 6, 56.5), "Red" to at(22.5, 6, 59.5))
    private val cauldrons = listOf(49 to 44, 54 to 41, 59 to 44, 57 to 42, 51 to 42)

    private fun necron(run: Simulator.Run) = Script(listOf("f7", "m7", "necron"), BlockPos(54, 128, 54), { level ->
        clearFloor(level)
        Arena.floor(level, 48..98, 223, 18..66, 12)
        Arena.floor(level, 48..98, 168, 18..66, 12)
        Arena.floor(level, 84..112, 118, 70..126, 10)
        Arena.floor(level, 30..80, 63, 50..106, 12)
        if (run == Simulator.Run.M7) Arena.floor(level, 5..105, 5, 36..138, 22)
    }, buildList {
        clear(run)
        phase("Maxor", 14, MAXOR) {
            say("[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!")
            mob("wither", at(73, 226, 46), name = "§5§lMaxor")
            later(40) { say("$selfName picked up an Energy Crystal!") }
            later(90) {
                summon("end_crystal", at(75.5, 224, 32.5))
                say("1/2 Energy Crystals are now active!")
            }
            later(130) { say("2/2 Energy Crystals are now active!") }
            later(170) { say("[BOSS] Maxor: YOU TRICKED ME!") }
        }
        phase("Storm", 15, at(73, 169, 30)) {
            say("[BOSS] Storm: Pathetic Maxor, just like expected.")
            mob("wither", at(73, 172, 46), name = "§b§lStorm")
            later(80) { say("[BOSS] Storm: ENERGY HEED MY CALL!") }
            later(230) { say("[BOSS] Storm: I should have known that I stood no chance.") }
        }
        phase("Terminals", 30, at(100, 119, 96), yaw = -90f) { terminals() }
        phase("Goldor", 8) {
            say("The Core entrance is opening!")
            mob("wither", at(98, 121, 110), name = "§7§lGoldor")
        }
        phase("Necron", 12, at(54, 64, 70)) {
            say("[BOSS] Necron: You went further than any human before, congratulations.")
            mob("wither", at(54, 67, 86), name = "§c§lNecron")
        }
        if (run == Simulator.Run.F7) phase("Cleared", 5) {
            say("[BOSS] Necron: All this, for nothing...")
            defeated("Maxor, Storm, Goldor, and Necron")
        } else {
            phase("Relics", 8, DRAGONS) {
                say("[BOSS] Necron: All this, for nothing...")
                for ((x, z) in cauldrons) {
                    place(x, 6, z, Blocks.SMOOTH_STONE)
                    place(x, 7, z, Blocks.CAULDRON)
                }
                later(RELIC_TICKS) {
                    for ((name, position) in relics) summon(
                        "armor_stand", position,
                        "Invisible:1b,NoGravity:1b,equipment:{head:{id:\"minecraft:player_head\",count:1,components:{\"minecraft:custom_name\":\"$name Relic\"}}}",
                    )
                    TestItems.give(Simulator.player, TestItems.TestItem.RELIC)
                }
            }
            phase("Dragons", 30) {
                say("[BOSS] Wither King: You... again?")
                WitherDragonsEnum.entries.forEachIndexed { index, dragon -> later(10 + index * 60) { dragon(dragon) } }
            }
            phase("Cleared", 5) {
                say("[BOSS] Wither King: Incredible. You did what I couldn't do myself.")
                defeated("Maxor, Storm, Goldor, and Necron")
            }
        }
    })

    /** As long as on Hypixel, which is also what Relic Timer starts with. */
    private const val RELIC_TICKS = 42

    /** The flames that announce [dragon], the dragon 5 seconds later, and its death 7 seconds after that. */
    fun dragon(dragon: WitherDragonsEnum) {
        val pos = dragon.spawnPos
        val tag = "skyfart_dragon_${dragon.name.lowercase()}"
        with(dragon.statuePos) { place(x, y, z, Blocks.SMOOTH_STONE) }
        Simulator.command("particle minecraft:flame ${pos.x}.0 19.0 ${pos.z}.0 2 3 2 0 20 force")
        later(105) {
            mob("ender_dragon", at(pos.x, pos.y, pos.z), tag = tag)
            later(5) { health(tag, 1_000_000_000f) }
            later(60) { health(tag, 300_000_000f) }
            later(140) {
                health(tag, 0f)
                later(5) { Simulator.remove(tag) }
            }
        }
    }

    private fun terminals() {
        val self = selfName
        say("[BOSS] Goldor: Who dares trespass into my domain?")
        for ((index, position) in listOf(at(110.5, 120, 74.5), at(110.5, 121, 80.5), at(90.5, 119, 92.5), at(90.5, 119, 101.5)).withIndex()) {
            stand("Inactive Terminal", position, "skyfart_terminal$index")
            stand("CLICK HERE", position.subtract(0.0, 0.3, 0.0), "skyfart_terminal$index")
        }
        stand("Inactive", at(108.5, 121, 94), "skyfart_device")
        for ((index, position) in listOf(at(106.5, 121, 113.5), at(94.5, 121, 113.5)).withIndex()) stand("Not Activated", position, "skyfart_lever$index")
        mob("wither", at(92, 121, 120), name = "§7§lGoldor")
        simonSays()

        fun done(ticks: Int, tag: String, line: String) = later(ticks) {
            Simulator.remove(tag)
            say(line)
        }
        done(100, "skyfart_terminal0", "$self activated a terminal! (1/7)")
        later(130) { say("Party > [MVP+] SimArcher: Melody 33%") }
        done(160, "skyfart_terminal1", "SimTank activated a terminal! (2/7)")
        done(220, "skyfart_lever0", "SimHealer activated a lever! (3/7)")
        done(280, "skyfart_device", "SimHealer completed a device! (4/7)")
        done(340, "skyfart_terminal2", "SimArcher activated a terminal! (5/7)")
        done(400, "skyfart_lever1", "$self activated a lever! (6/7)")
        later(430) { say("The gate has been destroyed!") }
        done(480, "skyfart_terminal3", "SimBerserk activated a terminal! (7/7)")
    }

    /** The wall of the Simon Says device shows three buttons, then puts the buttons up. */
    private fun simonSays() {
        val wall = (120..123).flatMap { y -> (92..95).map { z -> y to z } }
        for ((y, z) in wall) place(111, y, z, Blocks.OBSIDIAN)
        for ((index, spot) in listOf(121 to 93, 122 to 94, 120 to 92).withIndex()) {
            val (y, z) = spot
            later(40 + index * 10) { place(111, y, z, Blocks.SEA_LANTERN) }
            later(46 + index * 10) { place(111, y, z, Blocks.OBSIDIAN) }
        }
        val button = Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST)
        later(80) { for ((y, z) in wall) block(110, y, z, button) }
    }

    // --- Kuudra

    private val PLATFORM = at(-101.5, 79, -105.5)

    /** Where Triangle's player waits. */
    val TRIANGLE = at(-67.5, 76, -121.5)
    private val piles = Supply.entries.filter { it != Supply.None && it != Supply.Square }
    val spots = Supply.entries.filter { it != Supply.None }

    private fun kuudra() = Script(listOf("t5", "kuudra"), BlockPos(-101, 60, -105), { level ->
        Arena.floor(level, -124..-78, 78, -128..-82, 12)
        for (spot in spots) with(spot.pickUpSpot) { Arena.floor(level, x - 6..x + 6, 75, z - 6..z + 6, 4) }
        Arena.floor(level, -180..-142, 25, -190..-148, 10)
    }, buildList {
        phase("Pre-Spot", 6, TRIANGLE, yaw = 60f) {
            say("Starting in 1 second.")
            spotLabels()
            later(40) { say("[NPC] Elle: Head over to the main platform, I will join you when I get a bite!") }
        }
        phase("Supplies", 24) {
            spotLabels()
            spots.forEach(::giant)
            say("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!")
            later(30) { say("[NPC] Elle: Not again!") }
            later(60) { Simulator.command("title ${Simulator.player.stringUUID} title \"§8[§a||||||||||§7||||||||||§8] §a50%\"") }
            piles.forEachIndexed { index, pile ->
                later(100 + index * 55) {
                    Simulator.remove(giantTag(pile))
                    with(pile.dropOffSpot) { stand("✓ SUPPLIES RECEIVED ✓", at(x, y + 1, z)) }
                    say("[MVP+] ${if (index == 0) selfName else Simulator.party[index % 4].first} recovered one of Elle's supplies! (${index + 1}/${piles.size})")
                }
            }
        }
        phase("Build", 20, PLATFORM) {
            say("[NPC] Elle: OMG! Great work collecting my supplies!")
            for (pile in piles) with(pile.dropOffSpot) { stand("PROGRESS: 0%", at(x, y + 1, z), pileTag(pile)) }
            stand("Building Progress 0% (3 Players Helping)", at(-101.5, 82, -105.5), BUILD)
            for (percent in 5..100 step 5) later(percent * 7 / 2) {
                rename(BUILD, "Building Progress $percent% (${2 + percent % 3} Players Helping)")
                for (pile in piles) rename(pileTag(pile), "PROGRESS: $percent%")
            }
            later(60) { say(FRESH, "Party > [MVP+] SimTank: FRESH") }
        }
        phase("Eaten", 6, PLATFORM, yaw = 180f) {
            say("[NPC] Elle: Phew! The Ballista is finally ready! It should be strong enough to tank Kuudra's blows now!", "Elle has been eaten by Kuudra!")
            boss(at(-101, 70, -145), 100_000f)
        }
        phase("Stun", 12, at(-161, 26, -168)) {
            say("SimTank has been eaten by Kuudra!")
            val pods = listOf(BlockPos(-168, 28, -168), BlockPos(-153, 27, -173), BlockPos(-155, 29, -157))
            for (pod in pods) place(pod.x, pod.y, pod.z, Blocks.CRYING_OBSIDIAN)
            for (progress in 0..9) later(20 + progress * 18) { Simulator.level.destroyBlockProgress(POD_BREAKER, pods[0], progress) }
            later(205) {
                Simulator.level.destroyBlockProgress(POD_BREAKER, pods[0], -1)
                place(pods[0].x, pods[0].y, pods[0].z, Blocks.AIR)
            }
        }
        phase("DPS", 12, PLATFORM, yaw = 180f) {
            say("SimTank destroyed one of Kuudra's pods!")
            boss(at(-101, 70, -145), 100_000f)
            for (hit in 1..8) later(10 + hit * 20) { health(BOSS, 100_000f - hit * 9_000f) }
        }
        phase("Last Phase", 16, PLATFORM, yaw = 90f) {
            say("[NPC] Elle: POW! SURELY THAT'S IT! I don't think he has any more in him!")
            // Comes up below the platform, then goes to one side, like on Hypixel.
            boss(at(-101, 45, -106), 24_999f)
            later(20) { Simulator.find(BOSS)?.setPos(-140.0, 70.0, -106.0) }
            later(60, ::dropship)
            later(120, ::danger)
            for (hit in 1..9) later(100 + hit * 20) { health(BOSS, 24_999f - hit * 2_700f) }
        }
        phase("Cleared", 5) { say(RUN_END) }
    })

    const val FRESH = "Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!"
    const val RUN_END = "[NPC] Elle: Good job everyone. A hard fought battle come to an end. Let's get out of here before we run into any more trouble!"
    private const val BOSS = "skyfart_kuudra"
    private const val BUILD = "skyfart_build"
    private const val POD_BREAKER = -990

    private fun pileTag(pile: Supply) = "skyfart_pile_${pile.name.lowercase()}"
    fun giantTag(spot: Supply) = "skyfart_giant_${spot.name.lowercase()}"

    private fun spotLabels() = spots.forEach { label("§e${it.name}", Vec3.atCenterOf(it.pickUpSpot).add(0.0, 3.0, 0.0)) }

    /** One of the giants below the lava that carry a supply. */
    fun giant(spot: Supply) = with(spot.pickUpSpot) {
        mob("giant", at(x + 0.5, 64, z + 0.5), "equipment:{mainhand:{id:\"minecraft:player_head\",count:1}}", tag = giantTag(spot))
    }

    private fun boss(at: Vec3, health: Float) {
        mob("magma_cube", at, "Size:29,attributes:[{id:\"minecraft:max_health\",base:100000d}]", tag = BOSS)
        later(5) { health(BOSS, health) }
    }

    fun dropship() = mob("ghast", at(-101, 90, -90))

    /** The ground under you as before a tentacle hits: green, then yellow and red. */
    fun danger() {
        val pos = Simulator.player.blockPosition().below().immutable()
        val level = Simulator.level
        val before = level.getBlockState(pos)
        fun color(color: DyeColor) = Arena.set(level, pos, Blocks.DYED_TERRACOTTA.pick(color).defaultBlockState())
        color(DyeColor.LIME)
        later(30) { color(DyeColor.YELLOW) }
        later(45) { color(DyeColor.RED) }
        later(60) { Arena.set(level, pos, before) }
    }
}
