package com.skyfart.dev

import com.skyfart.commands.SkyFartCommand
import com.skyfart.commands.SkyFartCommand.Extra
import com.skyfart.commands.SkyFartCommand.Node
import com.skyfart.commands.SkyFartCommand.Token
import com.skyfart.utils.modMessage

/** `/sf dev`. */
internal object DevCommand {

    val extra = Extra(
        Node("dev", false, Node("location", true), Node("menu", true), Node("sim", true), Node("alert", true), Node("item", true), Node("log"), Node("mask")),
        listOf(
            "/sf dev §8- open the developer tools",
            "/sf dev location <f1-f7|m1-m7|t1-t5|garden|none> §8- pretend to be there (singleplayer only)",
            "/sf dev menu <${MockMenus.Mock.entries.joinToString("|") { it.id }}> §8- open a test menu (singleplayer only)",
            "/sf dev sim <${Simulator.Run.entries.joinToString("|") { it.id }}|next|stop> §8- pretend a whole run (singleplayer only)",
            "/sf dev alert <${TestAlerts.Alert.entries.joinToString("|") { it.id }}> §8- set off one alert (singleplayer only)",
            "/sf dev item <${TestItems.TestItem.entries.joinToString("|") { it.id }}> §8- get a test item (singleplayer only)",
            "/sf dev log §8- print what SkyFart sends to the server (on/off)",
            "/sf dev mask §8- dry run: stop what SkyFart would send and print it (on/off)",
        ),
    ) { args, _ -> dev(args) }

    private fun dev(args: List<Token>) {
        val value = args.getOrNull(1)?.text?.lowercase()
        when (args.firstOrNull()?.text?.lowercase()) {
            null -> DevScreen.open()
            "location" -> {
                val location = DevTools.Location.entries.firstOrNull { it.id == value }
                if (location == null || args.size != 2) return SkyFartCommand.usage("dev", "Give one place, such as f7, t5, garden or none.")
                DevTools.picked = location
                when {
                    location == DevTools.Location.REAL -> modMessage("SkyFart uses your real location again.")
                    DevTools.location == location -> modMessage("SkyFart now acts as if you were in §f${location.zone}§7.")
                    else -> modMessage("§f${location.zone}§7 is set, but it only counts in singleplayer worlds.")
                }
            }
            "menu" -> {
                val mock = MockMenus.Mock.entries.firstOrNull { it.id == value }
                if (mock == null || args.size != 2) return SkyFartCommand.usage("dev", "Give one test menu.")
                MockMenus.open(mock)
            }
            "sim" -> {
                val run = Simulator.Run.entries.firstOrNull { it.id == value }
                when {
                    args.size != 2 -> SkyFartCommand.usage("dev", "Give one run, next or stop.")
                    value == "next" -> Simulator.next()
                    value == "stop" -> Simulator.stop()
                    run != null -> Simulator.start(run)
                    else -> SkyFartCommand.usage("dev", "No run is named \"$value\".")
                }
            }
            "alert" -> {
                val alert = TestAlerts.Alert.entries.firstOrNull { it.id == value }
                if (alert == null || args.size != 2) return SkyFartCommand.usage("dev", "Give one alert.")
                TestAlerts.simulate(alert)
            }
            "item" -> {
                val item = TestItems.TestItem.entries.firstOrNull { it.id == value }
                if (item == null || args.size != 2) return SkyFartCommand.usage("dev", "Give one test item.")
                TestItems.give(item)
            }
            "log" -> {
                if (args.size != 1) return SkyFartCommand.usage("dev", "/sf dev log takes no arguments.")
                PacketMonitor.log = !PacketMonitor.log
                DevTools.save()
                modMessage(if (PacketMonitor.log) "§fPrinting every packet SkyFart sends." else "Packet log off.")
            }
            "mask" -> {
                if (args.size != 1) return SkyFartCommand.usage("dev", "/sf dev mask takes no arguments.")
                PacketMonitor.mask = !PacketMonitor.mask
                DevTools.save()
                modMessage(if (PacketMonitor.mask) "§fDry run on: what SkyFart would send is stopped and printed here." else "Dry run off: SkyFart's actions are sent again.")
            }
            else -> SkyFartCommand.usage("dev", "Unknown option \"${args[0].text}\".")
        }
    }
}
