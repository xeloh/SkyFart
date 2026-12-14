package com.skyfart.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Container position, hovered slot and slot clicks, used by inventory features and the dev self-test. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    @Accessor("leftPos")
    int getSkyfartLeftPos();

    @Accessor("topPos")
    int getSkyfartTopPos();

    @Accessor("imageWidth")
    int getSkyfartImageWidth();

    @Accessor("imageHeight")
    int getSkyfartImageHeight();

    @Accessor("hoveredSlot")
    Slot getSkyfartHoveredSlot();

    @Accessor("hoveredSlot")
    void setSkyfartHoveredSlot(Slot slot);

    /** The screen's own click path: goes through every hook on it, like a real click. */
    @Invoker("slotClicked")
    void skyfartSlotClicked(Slot slot, int slotId, int button, ContainerInput input);
}
