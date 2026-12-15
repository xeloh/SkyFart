package com.skyfart.features.impl.customize

/**
 * SkyBlock armor dyes and their colors. The hex values are the ones each dye's in-game lore states (as recorded in
 * the NotEnoughUpdates item repository). Animated dyes cycle between [hex] and [hex2].
 */
object SkyBlockDyes {
    class Dye(val name: String, val hex: Int, val hex2: Int? = null) {
        val animated: Boolean get() = hex2 != null
        val hexText: String get() = "#%06X".format(hex)
    }

    val all: List<Dye> = listOf(
        Dye("Warden", 0x034150, 0x009295),
        Dye("Necron", 0xE7413C),
        Dye("Archfiend", 0xB80036),
        Dye("Aquamarine", 0x7FFFD4),
        Dye("Bingo Blue", 0x002FA7),
        Dye("Bone", 0xE3DAC9),
        Dye("Brick Red", 0xCB4154),
        Dye("Byzantium", 0x702963),
        Dye("Carmine", 0x960018),
        Dye("Celadon", 0xACE1AF),
        Dye("Celeste", 0xB2FFFF),
        Dye("Chocolate", 0x7B3F00),
        Dye("Copper", 0xB87333),
        Dye("Cyclamen", 0xF56FA1),
        Dye("Dark Purple", 0x301934),
        Dye("Dung", 0x4F2A2A),
        Dye("Emerald", 0x50C878),
        Dye("Flame", 0xE25822),
        Dye("Frostbitten", 0x09D8EB),
        Dye("Holly", 0x3C6746),
        Dye("Iceberg", 0x71A6D2),
        Dye("Jade", 0x00A86B),
        Dye("Livid", 0xCEB7AA),
        Dye("Mango", 0xFDBE02),
        Dye("Matcha", 0x74A12E),
        Dye("Midnight", 0x50216C),
        Dye("Mocha", 0x967969),
        Dye("Nadeshiko", 0xF6ADC6),
        Dye("Nyanza", 0xE9FFDB),
        Dye("Pearlescent", 0x115555),
        Dye("Periwinkle", 0xCCCCFF),
        Dye("Pure Black", 0x000000),
        Dye("Pure Blue", 0x0013FF),
        Dye("Pure White", 0xFFFFFF),
        Dye("Pure Yellow", 0xFFF700),
        Dye("Sangria", 0xD40808),
        Dye("Secret", 0x7D7D7D),
        Dye("Treasure", 0xFCD12A),
        Dye("Wild Strawberry", 0xFF43A4),
    )

    fun byName(name: String): Dye? = all.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /** The color an animated dye shows now: a smooth back-and-forth between its two colors every few seconds. */
    fun colorNow(dye: Dye): Int {
        val second = dye.hex2 ?: return dye.hex
        val phase = (System.currentTimeMillis() % 4000L) / 4000.0
        val t = (1 - kotlin.math.cos(phase * 2 * Math.PI)) / 2
        fun mix(shift: Int): Int {
            val a = (dye.hex shr shift) and 0xFF
            val b = (second shr shift) and 0xFF
            return (a + (b - a) * t).toInt().coerceIn(0, 255) shl shift
        }
        return mix(16) or mix(8) or mix(0)
    }
}
