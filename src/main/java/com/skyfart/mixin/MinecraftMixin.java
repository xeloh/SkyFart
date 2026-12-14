package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.inventory.ProtectItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow @Final public net.minecraft.client.Options options;

    /**
     * Protect Item: the drop key outside of menus. The click is still consumed, so it does not fire later,
     * but a protected held item is not dropped.
     */
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private boolean skyfart$protectDrop(KeyMapping mapping, Operation<Boolean> original) {
        boolean clicked = original.call(mapping);
        if (clicked && mapping == this.options.keyDrop && ProtectItem.blockHeldDrop()) return false;
        return clicked;
    }
}
