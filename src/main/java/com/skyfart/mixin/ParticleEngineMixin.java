package com.skyfart.mixin;

import com.skyfart.features.impl.render.CleanView;
import com.skyfart.features.impl.render.HitParticles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hit Particles: particles made from options go through createParticle (drop, resize, copy); adapted from
 * LayBalt-QOL (The Unlicense). Clean View: block crumbs are added directly, so they are dropped in add.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void skyfart$skipHitParticle(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
        if (HitParticles.skip(options)) cir.setReturnValue(null);
    }

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void skyfart$hitParticleCreated(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
        Particle particle = cir.getReturnValue();
        if (particle != null) HitParticles.created((ParticleEngine) (Object) this, options, particle, x, y, z, xd, yd, zd);
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideBreaking(Particle particle, CallbackInfo ci) {
        if (CleanView.hideParticle(particle)) ci.cancel();
    }
}
