package com.skyfart.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
//? if <26.3 {
/*import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.MonitorManager;
import com.mojang.blaze3d.platform.VideoMode;
import com.skyfart.features.impl.misc.BorderlessFullscreen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Borderless Fullscreen on Minecraft 26.2: fullscreen becomes an undecorated window at the monitor's bounds instead
 * of an exclusive fullscreen mode. 26.3 has its own borderless mode, so this mixin is empty there.
 */
@Mixin(Window.class)
//? if >=26.3 {
public abstract class WindowMixin {
}
//?} else {
/*public abstract class WindowMixin implements com.skyfart.utils.BorderlessWindow {

    @Shadow @Final private MonitorManager monitorManager;
    @Shadow @Final private long handle;
    @Shadow private boolean fullscreen;
    @Shadow private int windowedX;
    @Shadow private int windowedY;
    @Shadow private int windowedWidth;
    @Shadow private int windowedHeight;
    @Shadow private int x;
    @Shadow private int y;
    @Shadow private int width;
    @Shadow private int height;
    @Shadow protected abstract void setMode();

    @Unique private boolean skyfart$borderless;

    @Inject(method = "setMode", at = @At("HEAD"), cancellable = true)
    private void skyfart$borderlessMode(CallbackInfo ci) {
        if (this.fullscreen && BorderlessFullscreen.active()) {
            Monitor monitor = this.monitorManager.findBestMonitor((Window) (Object) this);
            if (monitor == null) return;
            boolean wasExclusive = GLFW.glfwGetWindowMonitor(this.handle) != 0L;
            if (!this.skyfart$borderless && !wasExclusive) {
                this.windowedX = this.x;
                this.windowedY = this.y;
                this.windowedWidth = this.width;
                this.windowedHeight = this.height;
            }
            VideoMode mode = monitor.currentMode();
            this.x = monitor.x();
            this.y = monitor.y();
            this.width = mode.getWidth();
            this.height = mode.getHeight();
            GLFW.glfwSetWindowAttrib(this.handle, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
            GLFW.glfwSetWindowMonitor(this.handle, 0L, this.x, this.y, this.width, this.height, -1);
            this.skyfart$borderless = true;
            ci.cancel();
        } else if (this.skyfart$borderless) {
            // Leaving borderless (to a window, or to exclusive fullscreen): borders back, and the window's own bounds
            // back so vanilla keeps them as the windowed size, then vanilla places it.
            GLFW.glfwSetWindowAttrib(this.handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
            this.x = this.windowedX;
            this.y = this.windowedY;
            this.width = this.windowedWidth;
            this.height = this.windowedHeight;
            this.skyfart$borderless = false;
        }
    }

    @Override
    public void skyfart$reapply() {
        if (this.fullscreen) this.setMode();
    }
}
*///?}
