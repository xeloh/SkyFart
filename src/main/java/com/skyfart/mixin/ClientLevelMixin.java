package com.skyfart.mixin;

import com.skyfart.features.impl.render.BlazeSlayer;
import com.skyfart.features.impl.render.CleanView;
import com.skyfart.features.impl.render.HideWorldEffects;
import com.skyfart.features.impl.render.HitParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide World Effects (large explosion particles) and Blaze Slayer (particles in the boss). Every client particle goes through doAddParticle. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @Inject(method = "doAddParticle", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideParticle(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShowParticles, double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci) {
        if (HideWorldEffects.hideParticle(particle) || BlazeSlayer.hideParticle(particle) || CleanView.hideParticle(particle, x, y, z)
            || HitParticles.blocked(particle)) ci.cancel();
    }
}
