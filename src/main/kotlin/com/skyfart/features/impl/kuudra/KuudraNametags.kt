package com.skyfart.features.impl.kuudra

import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.utils.skyblock.KuudraUtils
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand

/**
 * The floating `[Lv..]` name tags of Kuudra's mobs are only left out when drawing (`EntityRendererEventsMixin`); the
 * entities stay. After the same option in IQAddons (Apache-2.0), see THIRD_PARTY_NOTICES.md.
 */
object KuudraNametags : Module(
    name = "Hide Mob Nametags",
    category = Category.KUUDRA,
    description = "Hides the name tags of the mobs in Kuudra so you can see the supplies and Kuudra."
) {
    private val keepKuudra by BooleanSetting("Keep Kuudra's", true, desc = "Still shows the name tag of Kuudra himself.")

    @JvmStatic
    fun shouldHide(entity: Entity): Boolean {
        if (!enabled || entity !is ArmorStand || !KuudraUtils.inKuudra) return false
        val name = entity.customName?.string ?: return false
        return "[Lv" in name && !(keepKuudra && "Kuudra" in name)
    }
}
