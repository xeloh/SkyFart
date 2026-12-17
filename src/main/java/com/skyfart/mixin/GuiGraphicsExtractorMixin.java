package com.skyfart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.skyfart.features.impl.inventory.InventoryScale;
import com.skyfart.features.impl.inventory.ScrollableTooltips;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionfc;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {

    @Shadow @Final private Matrix3x2fStack pose;

    // --- Scrollable Tooltips. `tooltip` has an extra parameter on 26.3.

    /** Move and zoom the tooltip around its anchor. */
    @WrapMethod(method = "tooltip")
    //? if >=26.3 {
    private void skyfart$scrollTooltip(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, Identifier style, boolean spaceAfterFirst, Operation<Void> original) {
    //?} else {
    /*private void skyfart$scrollTooltip(Font font, List<ClientTooltipComponent> lines, int x, int y, ClientTooltipPositioner positioner, Identifier style, Operation<Void> original) {
    *///?}
        boolean pushed = ScrollableTooltips.push(this.pose, x, y);
        try {
            //? if >=26.3 {
            original.call(font, lines, x, y, positioner, style, spaceAfterFirst);
            //?} else {
            /*original.call(font, lines, x, y, positioner, style);
            *///?}
        } finally {
            if (pushed) this.pose.popMatrix();
        }
    }

    // --- Inventory Scale

    /** Keep tooltips inside the scaled screen bounds. */
    @ModifyExpressionValue(method = "tooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiWidth()I"))
    private int skyfart$tooltipWidth(int width) {
        return skyfart$unscale(width);
    }

    @ModifyExpressionValue(method = "tooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiHeight()I"))
    private int skyfart$tooltipHeight(int height) {
        return skyfart$unscale(height);
    }

    /*
     * Picture-in-picture elements (the player in the inventory, skins, books, banners) are positioned in screen
     * space and ignore the pose, so a scaled container has to scale their bounds (and model scale) itself.
     */

    @WrapMethod(method = "entity")
    private void skyfart$scaleEntity(EntityRenderState state, float scale, Vector3fc translation, Quaternionfc rotation, Quaternionfc cameraAngle, int x0, int y0, int x1, int y1, Operation<Void> original) {
        float s = InventoryScale.getRenderScale();
        original.call(state, scale * s, translation, rotation, cameraAngle, skyfart$scale(x0, s), skyfart$scale(y0, s), skyfart$scale(x1, s), skyfart$scale(y1, s));
    }

    @WrapMethod(method = "skin")
    private void skyfart$scaleSkin(Model.Simple model, Identifier texture, float scale, float rotationX, float rotationY, float pivotY, int x0, int y0, int x1, int y1, Operation<Void> original) {
        float s = InventoryScale.getRenderScale();
        original.call(model, texture, scale * s, rotationX, rotationY, pivotY, skyfart$scale(x0, s), skyfart$scale(y0, s), skyfart$scale(x1, s), skyfart$scale(y1, s));
    }

    @WrapMethod(method = "book")
    private void skyfart$scaleBook(BookModel model, Identifier texture, float scale, float open, float flip, int x0, int y0, int x1, int y1, Operation<Void> original) {
        float s = InventoryScale.getRenderScale();
        original.call(model, texture, scale * s, open, flip, skyfart$scale(x0, s), skyfart$scale(y0, s), skyfart$scale(x1, s), skyfart$scale(y1, s));
    }

    @WrapMethod(method = "bannerPattern")
    private void skyfart$scaleBanner(BannerFlagModel flag, DyeColor baseColor, BannerPatternLayers patterns, int x0, int y0, int x1, int y1, Operation<Void> original) {
        float s = InventoryScale.getRenderScale();
        original.call(flag, baseColor, patterns, skyfart$scale(x0, s), skyfart$scale(y0, s), skyfart$scale(x1, s), skyfart$scale(y1, s));
    }

    @Unique
    private static int skyfart$scale(int value, float scale) {
        return scale == 1f ? value : Math.round(value * scale);
    }

    @Unique
    private static int skyfart$unscale(int value) {
        float scale = InventoryScale.getRenderScale();
        return scale == 1f ? value : (int) (value / scale);
    }
}
