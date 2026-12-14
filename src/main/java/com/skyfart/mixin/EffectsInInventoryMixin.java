package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Replace Roman Numerals: potion effect levels next to the inventory ("Speed II" → "Speed 2"). */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryMixin {

    @ModifyReturnValue(method = "getEffectName", at = @At("RETURN"))
    private Component skyfart$effectName(Component name) {
        return ReplaceRomanNumerals.effectName(name);
    }
}
