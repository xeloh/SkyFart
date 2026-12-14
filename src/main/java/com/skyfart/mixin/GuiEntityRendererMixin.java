package com.skyfart.mixin;

import com.skyfart.features.impl.render.PlayerSize;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Player Size: marks entity previews drawn into menus (inventory player model and similar). */
@Mixin(GuiEntityRenderer.class)
public abstract class GuiEntityRendererMixin {

    @Inject(method = "renderToTexture", at = @At("HEAD"))
    private void skyfart$uiStart(CallbackInfo ci) {
        PlayerSize.renderingUi = true;
    }

    @Inject(method = "renderToTexture", at = @At("RETURN"))
    private void skyfart$uiEnd(CallbackInfo ci) {
        PlayerSize.renderingUi = false;
    }
}
