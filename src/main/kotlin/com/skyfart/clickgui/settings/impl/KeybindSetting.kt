package com.skyfart.clickgui.settings.impl

import androidx.compose.runtime.*
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.platform.InputConstants
import com.skyfart.clickgui.settings.RenderableSetting
import com.skyfart.clickgui.settings.Saving
import com.skyfart.clickgui.ui.SettingRow
import com.skyfart.clickgui.ui.components.Pill
import com.skyfart.utils.Colors
import com.skyfart.utils.Keys
import com.skyfart.ui.compose.onFocusChanged
import com.skyfart.ui.compose.onKey
import com.skyfart.ui.compose.pointerInput

class KeybindSetting(
    name: String,
    override val default: InputConstants.Key,
    desc: String
) : RenderableSetting<InputConstants.Key>(name, desc), Saving {

    constructor(name: String, defaultKeyCode: Int, desc: String = "") : this(name, Keys.KEYBOARD.getOrCreate(defaultKeyCode), desc)

    override var value: InputConstants.Key = default
    val boundKey: InputConstants.Key get() = value

    var onPress: (() -> Unit)? = null

    private var namedKey: InputConstants.Key? = null
    private var keyName = ""

    private val boundName: String
        get() {
            val key = value
            if (key !== namedKey) {
                namedKey = key
                keyName = key.displayName.string
            }
            return keyName
        }

    fun onPress(block: () -> Unit): KeybindSetting {
        onPress = block
        return this
    }

    @Composable
    override fun Content() {
        var listening by remember { mutableStateOf(false) }

        SettingRow {
            Pill(
                { boundName },
                color = { if (listening) Colors.MINECRAFT_GRAY.rgba else Colors.WHITE.rgba },
            )
                .pointerInput { event ->
                    when {
                        listening -> {
                            value = InputConstants.Type.MOUSE.getOrCreate(event.button())
                            listening = false
                        }
                        event.button() == InputConstants.MOUSE_BUTTON_LEFT -> listening = true
                        else -> return@pointerInput event.button() == InputConstants.MOUSE_BUTTON_RIGHT
                    }
                    true
                }
                .onKey { event ->
                    if (!listening) return@onKey false
                    when (event.key) {
                        InputConstants.KEY_ESCAPE, InputConstants.KEY_BACKSPACE -> value = InputConstants.UNKNOWN
                        InputConstants.KEY_RETURN -> Unit
                        else -> value = InputConstants.getKey(event)
                    }
                    listening = false
                    true
                }
                .onFocusChanged { if (!it) listening = false }
        }
    }

    override fun write(gson: Gson): JsonElement = JsonPrimitive(value.name)

    override fun read(element: JsonElement, gson: Gson) {
        value = element.asString?.let(InputConstants::getKey) ?: return
    }
}
