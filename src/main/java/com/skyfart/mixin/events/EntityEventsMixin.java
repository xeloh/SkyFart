package com.skyfart.mixin.events;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//? if >=26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.PositionPath;
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import java.util.Optional;
*///?}
import com.skyfart.events.EntityEvent;
import com.skyfart.features.impl.dungeon.Highlight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(Entity.class)
public abstract class EntityEventsMixin {

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void skyfart$onGetTeamColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity)(Object)this;

        Integer color = Highlight.getTeammateColor(self);
        if (color != null) cir.setReturnValue(color);
    }

    //? if >=26.3 {
    @WrapOperation(
            method = "moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;FFZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/InterpolationHandler;interpolateTo(Lnet/minecraft/world/entity/PositionPath;FFZ)Z")
    )
    private boolean skyfart$onMoveOrInterpolateTo(InterpolationHandler instance, PositionPath position, float yRot, float xRot, boolean hasRotation, Operation<Boolean> original) {
        boolean result = original.call(instance, position, yRot, xRot, hasRotation);
        Entity entity = (Entity) (Object) this;
        new EntityEvent.Move(entity, position != null ? position.endPosition() : Vec3.ZERO, yRot, xRot, entity.onGround()).postAndCatch();
        return result;
    }
    //?} else {
    /*@WrapMethod(method = "moveOrInterpolateTo(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V")
    private void skyfart$onMoveOrInterpolateTo(Optional<Vec3> position, Optional<Float> yRot, Optional<Float> xRot, Operation<Void> original) {
        Entity entity = (Entity) (Object) this;
        // Before the original call when nothing interpolates, so handlers still see the old position.
        EntityEvent.Move event = new EntityEvent.Move(entity, position.orElse(Vec3.ZERO), yRot.orElse(0f), xRot.orElse(0f), entity.onGround());
        original.call(position, yRot, xRot);
        event.postAndCatch();
    }
    *///?}
}
