package com.skyfart.utils

import com.mojang.blaze3d.platform.InputConstants

/**
 * Keyboard keys as [InputConstants.getKey] builds them from a key event: the `InputConstants.KEY_*` values with the
 * key type of the version. 26.3 moved keyboard input to SDL, where `KEY_*` are scancodes of type `KEYBOARD`
 * (the `KEYCODE_*` constants are SDL key codes, which key events do not use); 26.2 has GLFW key symbols of type
 * `KEYSYM`. The values differ per version, so use these constants instead of literal numbers.
 */
object Keys {
    //? if >=26.3 {
    val KEYBOARD: InputConstants.Type = InputConstants.Type.KEYBOARD
    //?} else {
    /*val KEYBOARD: InputConstants.Type = InputConstants.Type.KEYSYM
    *///?}

    const val F: Int = InputConstants.KEY_F
    const val K: Int = InputConstants.KEY_K
    const val L: Int = InputConstants.KEY_L
    const val LEFT: Int = InputConstants.KEY_LEFT
    const val RIGHT: Int = InputConstants.KEY_RIGHT
    const val MINUS: Int = InputConstants.KEY_MINUS
    const val EQUALS: Int = InputConstants.KEY_EQUALS

    private val DIGITS = intArrayOf(
        InputConstants.KEY_0, InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3, InputConstants.KEY_4,
        InputConstants.KEY_5, InputConstants.KEY_6, InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9,
    )

    /** The key of digit [n] (0-9) on the main keyboard row. */
    fun digit(n: Int): Int = DIGITS[n]
}
