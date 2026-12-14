package com.skyfart.utils;

/** Borderless Fullscreen (Minecraft 26.2): implemented on the game window by WindowMixin. */
public interface BorderlessWindow {
    /** Applies fullscreen again if the window is in fullscreen, so a change of the module takes effect. */
    void skyfart$reapply();
}
