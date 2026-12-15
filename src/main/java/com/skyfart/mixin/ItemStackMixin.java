package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals;
import com.skyfart.features.impl.misc.StreamerTags;
import com.skyfart.features.impl.render.NoGlintSkulls;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replace Roman Numerals and Streamer Mode (ranks and levels): rewrite the finished tooltip of every item. A low priority (high number) makes this run
 * after other mods' changes to the same list, including Fabric's tooltip callback.
 */
@Mixin(value = ItemStack.class, priority = 2000)
public abstract class ItemStackMixin {

    @ModifyReturnValue(method = "getTooltipLines", at = @At("RETURN"))
    private List<Component> skyfart$romanNumerals(List<Component> lines) {
        return StreamerTags.maskAll(ReplaceRomanNumerals.tooltip(lines));
    }

    /** Disable Glint & Skulls: no enchantment glint. */
    @ModifyReturnValue(method = "hasFoil", at = @At("RETURN"))
    private boolean skyfart$noGlint(boolean foil) {
        return NoGlintSkulls.foil(foil);
    }
}
