package com.skyfart.features.impl.render

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import net.minecraft.ChatFormatting
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player

/**
 * Hides mob name tags: the health and level tags SkyBlock floats over mobs on invisible armor stands, and optionally
 * vanilla custom names on mobs. Player names and NPC names (which carry no health or level) stay. Only the tag is
 * hidden; the mob is still drawn. Hook: `EntityRendererMixin`. Written for SkyFart.
 */
object HideMobNametags : Module(
    name = "Hide Mob Nametags",
    category = Category.RENDER,
    description = "Hides mob health and level tags. Players and NPCs keep their names.",
) {
    private val healthTags by BooleanSetting("Health & Level Tags", true, desc = "Hides tags that show a mob's health (❤) or level ([Lv..]).")
    private val namedMobs by BooleanSetting("Named Mobs", false, desc = "Also hides custom names shown on the mobs themselves. Some NPCs are mobs, so this is off by default.")

    private val levelTag = Regex("""\[Lv\s?\d+]""")

    fun plainName(entity: Entity): String? = entity.customName?.string?.let { ChatFormatting.stripFormatting(it) }

    @JvmStatic
    fun hideName(entity: Entity): Boolean {
        if (!enabled || entity is Player) return false
        if (entity is ArmorStand) {
            if (!healthTags) return false
            val name = plainName(entity) ?: return false
            return '❤' in name || levelTag.containsMatchIn(name)
        }
        return namedMobs && entity is LivingEntity && entity.hasCustomName()
    }
}
