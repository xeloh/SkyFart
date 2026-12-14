package com.skyfart.mixin;

import com.skyfart.utils.TintedParticle;
import net.minecraft.client.particle.CritParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hit Particles: crit and sharpness particles (both CritParticle) keep a recolor. Vanilla fades their green and blue
 * each tick, so the chosen color is set again after every tick.
 */
@Mixin(CritParticle.class)
public abstract class CritParticleMixin implements TintedParticle {
    @Unique private boolean skyfart$tinted;
    @Unique private float skyfart$r;
    @Unique private float skyfart$g;
    @Unique private float skyfart$b;

    @Override
    public void skyfart$tint(float r, float g, float b) {
        this.skyfart$tinted = true;
        this.skyfart$r = r;
        this.skyfart$g = g;
        this.skyfart$b = b;
        ((CritParticle) (Object) this).setColor(r, g, b);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void skyfart$keepTint(CallbackInfo ci) {
        if (this.skyfart$tinted) ((CritParticle) (Object) this).setColor(this.skyfart$r, this.skyfart$g, this.skyfart$b);
    }
}
