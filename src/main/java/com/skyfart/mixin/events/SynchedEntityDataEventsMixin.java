package com.skyfart.mixin.events;

import com.skyfart.events.EntityEvent;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(SynchedEntityData.class)
public class SynchedEntityDataEventsMixin {
    @Final
    @Shadow
    private SyncedDataHolder entity;

    @Inject(method = "assignValues", at = @At("TAIL"))
    private void skyfart$onAssignValues(List<SynchedEntityData.DataValue<?>> items, CallbackInfo ci) {
        if (this.entity instanceof Entity self && self.level().isClientSide()) new EntityEvent.SetData(self, items).postAndCatch();
    }
}
