package com.skyfart.mixin.events;

import com.skyfart.events.SetSlotEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(AbstractContainerMenu.class)
public class AbstractContainerMenuEventsMixin {

    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Inject(method = "setItem", at = @At("TAIL"))
    private void skyfart$postSetSlot(int slot, int stateId, ItemStack itemStack, CallbackInfo ci) {
        if (Minecraft.getInstance().isSameThread()) new SetSlotEvent(slot, itemStack, slots, (AbstractContainerMenu) (Object) this, false).postAndCatch();
    }

    /** A server may also fill a whole menu at once instead of slot by slot. */
    @Inject(method = "initializeContents", at = @At("TAIL"))
    private void skyfart$postContents(int stateId, List<ItemStack> items, ItemStack carried, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (menu instanceof InventoryMenu || !Minecraft.getInstance().isSameThread()) return;
        for (int slot = 0; slot < items.size(); slot++) new SetSlotEvent(slot, items.get(slot), slots, menu, true).postAndCatch();
    }
}
