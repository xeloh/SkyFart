package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skyfart.features.impl.inventory.InventoryButtons;
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Replace Roman Numerals: potion effect levels next to the inventory ("Speed II" → "Speed 2").
 * Inventory Buttons: the effects move past the buttons on the right.
 */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryMixin {

    @Shadow @Final private AbstractContainerScreen<?> screen;

    @ModifyExpressionValue(
        method = {"canSeeEffects", "extractRenderState"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;imageWidth:I", opcode = Opcodes.GETFIELD)
    )
    private int skyfart$besideButtons(int imageWidth) {
        return imageWidth + InventoryButtons.reserved(this.screen, InventoryButtons.Side.RIGHT);
    }

    @ModifyReturnValue(method = "getEffectName", at = @At("RETURN"))
    private Component skyfart$effectName(Component name) {
        return ReplaceRomanNumerals.effectName(name);
    }
}
