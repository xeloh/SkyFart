package com.skyfart.utils

import com.skyfart.utils.skyblock.Island
import net.fabricmc.loader.api.FabricLoader

/**
 * What the developer tools in `src/dev` (`/sf dev`, the self-test) change in SkyFart. They are found through the Fabric
 * entrypoint `skyfart:dev`. The public jars are built without that folder, and then every answer here is the normal one.
 */
interface DevHooks {
    /** Where SkyFart should act as if you were, or null for your real location. */
    val place: Place?

    /** Whether the self-test is running. */
    val testing: Boolean

    /** Called once when the game starts, after the modules are registered. */
    fun init()

    /** Called once when everything else has started. */
    fun start()

    /** True if the key that [feature] holds must not count as held. */
    fun masksKey(feature: String, key: String): Boolean

    /** The SkyFart class whose code is running, or null if it is the game's own doing. */
    fun origin(): String?

    class Place(val island: Island, val zone: String)
}

/** [DevHooks] of this game: the developer tools if they are built in, else nothing. */
object Dev {
    internal val tools: DevHooks? by lazy { FabricLoader.getInstance().getEntrypoints("skyfart:dev", DevHooks::class.java).firstOrNull() }

    val place: DevHooks.Place? get() = tools?.place
    val testing: Boolean get() = tools?.testing == true

    fun masksKey(feature: String, key: String): Boolean = tools?.masksKey(feature, key) == true

    @JvmStatic
    fun origin(): String? = tools?.origin()
}
