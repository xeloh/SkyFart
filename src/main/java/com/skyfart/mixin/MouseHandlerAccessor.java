package com.skyfart.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the dev self-test place the cursor (in window pixels). */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Accessor("xpos")
    void setSkyfartXpos(double x);

    @Accessor("ypos")
    void setSkyfartYpos(double y);
}
