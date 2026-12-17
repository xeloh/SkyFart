package com.skyfart.mixin.events;

import com.skyfart.events.ParticleEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(ClientLevel.class)
public class ClientLevelEventsMixin {

    @Inject(method = "doAddParticle", at = @At("HEAD"), cancellable = true)
    private void skyfart$onAddParticle(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShowParticles, double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci) {
        if (new ParticleEvent(particle, overrideLimiter, alwaysShowParticles, x, y, z, xd, yd, zd).postAndCatch()) ci.cancel();
    }
}
