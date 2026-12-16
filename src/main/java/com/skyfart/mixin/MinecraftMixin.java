package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.inventory.ProtectItem;
import com.skyfart.features.impl.inventory.SlotBinding;
import com.skyfart.features.impl.misc.FarmKeys;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.CameraType;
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
     * Protect Item and Slot Locking: the drop key (and, for locked slots, the swap-offhand key) outside of menus. The click is still consumed, so it does not fire later,
     * but a protected held item is not dropped.
     */
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private boolean skyfart$protectDrop(KeyMapping mapping, Operation<Boolean> original) {
        boolean clicked = original.call(mapping);
        if (!clicked) return false;
        if (mapping == this.options.keyDrop && (ProtectItem.blockHeldDrop() || SlotBinding.blockHeldDrop())) return false;
        if (mapping == this.options.keySwapOffhand && SlotBinding.blockOffhandSwap()) return false;
        return clicked;
    }

    /** Farm Keys Toggler: the attack key counts as held while you hold the extra one. */
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean skyfart$holdAttack(KeyMapping mapping, Operation<Boolean> original) {
        return original.call(mapping) || FarmKeys.holdsAttack(mapping);
    }

    /** Camera Utils: the perspective key skips the front camera. */
    @ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"))
    private CameraType skyfart$skipFrontCamera(CameraType next) {
        return CameraUtils.nextPerspective(next);
    }
}
