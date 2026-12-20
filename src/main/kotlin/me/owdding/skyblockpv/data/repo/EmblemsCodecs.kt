package me.owdding.skyblockpv.data.repo

import me.owdding.ktcodecs.GenerateCodec
import me.owdding.ktmodules.Module
import me.owdding.skyblockpv.SkyBlockPv
import net.minecraft.network.chat.Component

@Module
object EmblemsCodecs {

    val emblems: List<Emblem> by SkyBlockPv.repoDelegate("pv/emblems", emptyList())

    fun getEmblem(id: String) = emblems.find { it.id.equals(id, true) }
    fun isEmblemKnown(id: String) = emblems.map { it.id }.contains(id)

    @GenerateCodec
    data class Emblem(
        val id: String,
        val family: String,
        val name: String,
        val icon: Component,
    )
}
