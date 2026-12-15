package com.skyfart.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Farm Keys Toggler: a press of the extra attack key counts as a click of the real one. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {

    @Accessor("clickCount")
    int getSkyfartClickCount();

    @Accessor("clickCount")
    void setSkyfartClickCount(int clicks);
}
