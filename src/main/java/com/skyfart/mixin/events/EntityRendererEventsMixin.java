package com.skyfart.mixin.events;

import com.skyfart.features.impl.dungeon.Highlight;
import com.skyfart.features.impl.dungeon.puzzlesolvers.PuzzleSolvers;
import com.skyfart.features.impl.kuudra.KuudraNametags;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds the event bus. Ported from Odin's mixins (BSD-3-Clause, Copyright (c) 2025, odtheking); see THIRD_PARTY_NOTICES.md. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererEventsMixin<T extends Entity> {

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    //? if >=26.3 {
    private void skyfart$onRender(T entity, Frustum culler, double camX, double camY, double camZ, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*private void skyfart$onRender(T entity, Frustum culler, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
    *///?}
        if (!cir.getReturnValueZ()) return;

        if (PuzzleSolvers.shouldHideBlaze(entity) || Highlight.shouldHideTag(entity) || KuudraNametags.shouldHide(entity)) cir.setReturnValue(false);
    }
}
