package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skyfart.features.impl.customize.CustomItems;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Worn armor of players, armor stands and mobs: draws the `/sf customize` look (type, dye) instead. */
@Mixin(HumanoidMobRenderer.class)
public class HumanoidMobRendererMixin {
    @ModifyExpressionValue(
        method = "getEquipmentIfRenderable",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;")
    )
    private static ItemStack skyfart$customLook(ItemStack stack) {
        return CustomItems.apply(stack);
    }
}
