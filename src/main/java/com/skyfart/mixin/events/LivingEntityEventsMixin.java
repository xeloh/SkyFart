package com.skyfart.mixin.events;

import com.skyfart.events.EntityEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEventsMixin {

    @Inject(method = "setItemSlot", at = @At("TAIL"))
    private void skyfart$onSetItemSlot(EquipmentSlot slot, ItemStack itemStack, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self.level().isClientSide()) new EntityEvent.SetItemSlot(self, slot, itemStack).postAndCatch();
    }
}
