package com.skyfart.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Container position, used by the dev self-test to hover a slot. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    @Accessor("leftPos")
    int getSkyfartLeftPos();

    @Accessor("topPos")
    int getSkyfartTopPos();
}
