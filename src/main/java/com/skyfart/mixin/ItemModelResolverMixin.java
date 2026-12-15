package com.skyfart.mixin;

import com.skyfart.features.impl.customize.CustomItems;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every drawn item (menus, hands, dropped items, frames) passes here: draws the `/sf customize` look instead. */
@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {
    @ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
    private ItemStack skyfart$customLook(ItemStack item) {
        return CustomItems.apply(item);
    }
}
