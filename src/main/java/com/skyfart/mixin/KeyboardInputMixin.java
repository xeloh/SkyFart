package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.skyfart.features.impl.misc.AutoSprint;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Auto Sprint: the sprint key counts as held while the forward key is. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Shadow @Final private Options options;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean skyfart$autoSprint(KeyMapping mapping, Operation<Boolean> original) {
        boolean down = original.call(mapping);
        if (mapping != this.options.keySprint) return down;
        return AutoSprint.holdSprint(down, this.options.keyUp.isDown());
    }
}
