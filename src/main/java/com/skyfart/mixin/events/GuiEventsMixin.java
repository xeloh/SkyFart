package com.skyfart.mixin.events;

import com.skyfart.events.ScreenCloseEvent;
import com.skyfart.events.ScreenEvent;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(Gui.class)
public class GuiEventsMixin {

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void skyfart$setScreen(Screen screen, CallbackInfo ci) {
        if (screen != null) new ScreenEvent.Open(screen).postAndCatch();
        else ScreenCloseEvent.INSTANCE.postAndCatch();
    }
}
