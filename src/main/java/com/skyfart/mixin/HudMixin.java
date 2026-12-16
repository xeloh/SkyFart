package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.skyfart.features.impl.hud.CustomCrosshair;
import com.skyfart.features.impl.inventory.ReplaceRomanNumerals;
import com.skyfart.features.impl.inventory.Tweaker;
import com.skyfart.features.impl.overlay.HideHunger;
import com.skyfart.features.impl.render.CameraUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {

    @Shadow @Final private static Identifier CROSSHAIR_SPRITE;

    /** Tweaker: hides the held item name shown above the hotbar. */
    @Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideHeldItemName(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (Tweaker.shouldHideHeldItemName()) ci.cancel();
    }

    /** Replace Roman Numerals: the held item name shown above the hotbar. */
    @ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component skyfart$heldItemName(Component name) {
        return ReplaceRomanNumerals.displayName(name);
    }

    /**
     * Custom Crosshair: draws SkyFart's crosshair instead of the vanilla sprite. Vanilla still decides whether a
     * crosshair is shown and still draws the attack indicator.
     */
    @WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void skyfart$customCrosshair(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, Operation<Void> original) {
        if (sprite == CROSSHAIR_SPRITE && CustomCrosshair.INSTANCE.getEnabled()) {
            CustomCrosshair.draw(graphics);
            return;
        }
        original.call(graphics, pipeline, sprite, x, y, width, height);
    }

    /** Hide Hunger: skips the hunger bar. */
    @Inject(method = "extractFood", at = @At("HEAD"), cancellable = true)
    private void skyfart$hideHunger(GuiGraphicsExtractor graphics, Player player, int yLineBase, int xRight, CallbackInfo ci) {
        if (HideHunger.shouldHide()) ci.cancel();
    }

    /** Camera Utils: skips the Nether portal texture. */
    @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void skyfart$hidePortal(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
        if (CameraUtils.hidePortal()) ci.cancel();
    }
}
