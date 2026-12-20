package com.skyfart.dev

import com.skyfart.commands.SkyFartCommand
import com.skyfart.utils.DevHooks

/** The Fabric entrypoint `skyfart:dev`: everything main knows about the developer tools goes through here. */
object DevEntrypoint : DevHooks {
    override val place: DevHooks.Place? get() = DevTools.location.place
    override val testing: Boolean get() = SelfTest.enabled

    override fun init() {
        SkyFartCommand.add(DevCommand.extra)
        DevTools.init()
    }

    override fun start() = SelfTest.init()

    override fun masksKey(feature: String, key: String): Boolean = PacketMonitor.maskKey(feature, key)

    override fun origin(): String? = PacketMonitor.origin()
}
