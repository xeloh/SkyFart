package com.skyfart.utils

import com.mojang.blaze3d.platform.InputConstants

/**
 * Key constants that differ between Minecraft versions: 26.3 moved keyboard input to SDL key codes,
 * 26.2 still uses GLFW key symbols.
 */
object Keys {
    //? if >=26.3 {
    val KEYBOARD: InputConstants.Type = InputConstants.Type.KEYBOARD
    const val F: Int = InputConstants.KEYCODE_F
    //?} else {
    /*val KEYBOARD: InputConstants.Type = InputConstants.Type.KEYSYM
    const val F: Int = InputConstants.KEY_F
    *///?}
}
