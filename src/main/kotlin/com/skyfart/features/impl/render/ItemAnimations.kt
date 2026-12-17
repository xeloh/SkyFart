/*
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Contains code adapted from DulkirMod-Fabric (https://github.com/inglettronald/DulkirMod-Fabric), MPL-2.0.
 */
package com.skyfart.features.impl.render

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import com.skyfart.SkyFart
import com.skyfart.SkyFart.mc
import com.skyfart.clickgui.settings.impl.ActionSetting
import com.skyfart.clickgui.settings.impl.BooleanSetting
import com.skyfart.clickgui.settings.impl.KeybindSetting
import com.skyfart.clickgui.settings.impl.NumberSetting
import com.skyfart.features.Category
import com.skyfart.features.Module
import com.skyfart.features.ModuleManager
import com.skyfart.utils.modMessage
import net.minecraft.tags.ItemTags
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.LivingEntity
import org.joml.Matrix4f
import java.io.File
import java.io.IOException
import java.util.Base64
import kotlin.math.roundToInt

/**
 * Animations & Size: one module for Item Animations (below) and Player Size (`PlayerSize`), each with its own
 * switch, both edited in the two-tab menu (`/sf animations`).
 *
 * Item Animations moves, rotates and scales the first-person held item, changes the swing speed, and has classic (1.7-style) options:
 * no re-equip dip, no drink/eat rotation and a sword block pose while the use key is held. Settings can be saved as
 * named presets and shared as clipboard strings with `/animations`.
 *
 * Ported from DulkirMod-Fabric's animations (MPL-2.0): the held item transform, cancel re-equip, rotationless drink
 * and `/animations import|export` (Base64 JSON on the clipboard). Its preset strings can be imported. The swing speed
 * hooks the swing duration instead of rewriting the swing each tick, X/Y/Z scale and the presets are SkyFart's own.
 * Hooks: `HeldItemRendererMixin`, `HeldItemTickMixin`, `LivingEntityMixin`.
 */
object ItemAnimations : Module(
    name = "Animations & Size",
    category = Category.RENDER,
    description = "Held item animations and player model size, edited in /sf animations.",
) {
    override val inClickGui: Boolean get() = false // its own menu

    private val openMenu by ActionSetting("Open Menu", desc = "Opens the Animations & Size menu (also /sf animations or /animations).") { AnimationsScreen.open(AnimationsScreen.Tab.ITEM_ANIMATIONS) }
    private val menuKey = +KeybindSetting("Menu Key", InputConstants.UNKNOWN, "Opens the Animations & Size menu.").onPress { AnimationsScreen.open(AnimationsScreen.Tab.ITEM_ANIMATIONS) }

    /** The Item Animations part; Player Size has its own switch. */
    var itemAnimations: Boolean by BooleanSetting("Item Animations", true, desc = "Turns the held item animations on or off.")

    private var offsetX: Float by NumberSetting("X Offset", 0f, -1.5..1.5, 0.01, desc = "Moves the item right (+) or left (-). Mirrored for the off hand.")
    private var offsetY: Float by NumberSetting("Y Offset", 0f, -1.5..1.5, 0.01, desc = "Moves the item up (+) or down (-).")
    private var offsetZ: Float by NumberSetting("Z Offset", 0f, -1.5..1.5, 0.01, desc = "Moves the item away (-) or closer (+).")
    private var rotationX: Float by NumberSetting("X Rotation", 0f, -180.0..180.0, 1, desc = "Tilts the item forward or back.", unit = "°")
    private var rotationY: Float by NumberSetting("Y Rotation", 0f, -180.0..180.0, 1, desc = "Turns the item left or right.", unit = "°")
    private var rotationZ: Float by NumberSetting("Z Rotation", 0f, -180.0..180.0, 1, desc = "Rolls the item.", unit = "°")
    private var scaleX: Float by NumberSetting("X Scale", 1f, 0.1..2.0, 0.05, desc = "Width of the item.")
    private var scaleY: Float by NumberSetting("Y Scale", 1f, 0.1..2.0, 0.05, desc = "Height of the item.")
    private var scaleZ: Float by NumberSetting("Z Scale", 1f, 0.1..2.0, 0.05, desc = "Depth of the item.")
    private var swingSpeed: Float by NumberSetting("Swing Speed", 1f, 0.25..3.0, 0.05, desc = "1 is vanilla; higher swings faster. Only your own swing.", unit = "x")
    private var noReequip: Boolean by BooleanSetting("No Re-equip", false, desc = "Removes the dip when switching items or after attacking (1.7 style).")
    private var noDrinkRotation: Boolean by BooleanSetting("No Drink Rotation", false, desc = "Keeps food and potions in place while using them instead of turning them to your mouth.")
    private var blockAnimation: Boolean by BooleanSetting("1.7 Sword Block", false, desc = "1.7-style sword block pose while the use key is held with a sword.")
    private var offHand: Boolean by BooleanSetting("Apply to Off Hand", true, desc = "Also moves the off-hand item, mirrored.")
    private var ignoreHaste: Boolean by BooleanSetting("Ignore Haste", false, desc = "Your swing speed ignores Haste and Mining Fatigue, so it stays the same with any potion or beacon effect.")

    private val resetAction by ActionSetting("Reset", desc = "Resets every animation setting to vanilla.") { applyValues(Values()) }
    private val exportAction by ActionSetting("Export to Clipboard", desc = "Copies these settings as a string (also /animations export).") { export() }
    private val importAction by ActionSetting("Import from Clipboard", desc = "Applies a copied string (also /animations import).") { import() }

    /** Everything a preset holds. */
    data class Values(
        val x: Float = 0f, val y: Float = 0f, val z: Float = 0f,
        val rotX: Float = 0f, val rotY: Float = 0f, val rotZ: Float = 0f,
        val scaleX: Float = 1f, val scaleY: Float = 1f, val scaleZ: Float = 1f,
        val swingSpeed: Float = 1f,
        val noReequip: Boolean = false,
        val noDrinkRotation: Boolean = false,
        val blockAnimation: Boolean = false,
    )

    /** Built-in presets, by lower-case name. */
    val builtIn: Map<String, Values> = linkedMapOf(
        "default" to Values(),
        "classic" to Values(noReequip = true, noDrinkRotation = true, blockAnimation = true),
        "small" to Values(x = 0.08f, y = 0.06f, z = -0.05f, scaleX = 0.6f, scaleY = 0.6f, scaleZ = 0.6f, noReequip = true),
        "low" to Values(y = -0.15f, noReequip = true),
        "fast" to Values(swingSpeed = 1.6f, noReequip = true),
        "slow" to Values(swingSpeed = 0.6f),
    )

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val presetsFile = File(SkyFart.configDir, "animation_presets.json")
    val saved: LinkedHashMap<String, Values> = linkedMapOf()

    /** Built-in presets the player deleted; [restoreDefaults] brings them back. Declared before `init`, which fills it. */
    val hiddenBuiltIns: LinkedHashSet<String> = linkedSetOf()
    private const val HIDDEN_KEY = "_deletedDefaults"

    /** Setting names edited in the menu instead of the ClickGUI. */
    val POSITION_SETTINGS = listOf("X Offset", "Y Offset", "Z Offset", "X Rotation", "Y Rotation", "Z Rotation", "X Scale", "Y Scale", "Z Scale")
    val OPTION_SETTINGS = listOf("Swing Speed", "No Re-equip", "No Drink Rotation", "1.7 Sword Block", "Ignore Haste", "Apply to Off Hand")

    init {
        for (setting in PlayerSize.settings) registerSetting(setting)
        loadSaved()
        hideMenuSettings(this, listOf("Item Animations", "Open Menu", "Menu Key") + POSITION_SETTINGS + OPTION_SETTINGS + listOf("Reset", "Export to Clipboard", "Import from Clipboard") + PlayerSize.MENU_SETTINGS)
    }

    private val active get() = enabled && itemAnimations

    /** Turns the module and its Item Animations part on (applying a preset does this). */
    fun turnOn() {
        if (!enabled) toggle()
        itemAnimations = true
    }

    fun current() = Values(
        offsetX, offsetY, offsetZ, rotationX, rotationY, rotationZ, scaleX, scaleY, scaleZ,
        swingSpeed, noReequip, noDrinkRotation, blockAnimation,
    )

    fun applyValues(values: Values) {
        offsetX = values.x; offsetY = values.y; offsetZ = values.z
        rotationX = values.rotX; rotationY = values.rotY; rotationZ = values.rotZ
        scaleX = values.scaleX; scaleY = values.scaleY; scaleZ = values.scaleZ
        swingSpeed = values.swingSpeed
        noReequip = values.noReequip
        noDrinkRotation = values.noDrinkRotation
        blockAnimation = values.blockAnimation
        ModuleManager.saveAll()
    }

    // --- presets

    /** The built-in presets still in the list. */
    val visibleBuiltIns: Map<String, Values> get() = builtIn.filterKeys { it !in hiddenBuiltIns }

    fun preset(name: String): Values? = saved[name.lowercase()] ?: visibleBuiltIns[name.lowercase()]

    fun save(name: String) {
        saved[name.lowercase()] = current()
        writeSaved()
    }

    /** Deletes a saved preset, or removes a built-in one from the list. */
    fun delete(name: String): Boolean {
        val key = name.lowercase()
        val removed = saved.remove(key) != null || (key in builtIn && hiddenBuiltIns.add(key))
        if (removed) writeSaved()
        return removed
    }

    fun restoreDefaults() {
        hiddenBuiltIns.clear()
        writeSaved()
    }

    private fun loadSaved() {
        if (!presetsFile.exists()) return
        runCatching { readPresets(presetsFile.readText()) }
            .onSuccess { (presets, hidden) ->
                saved += presets
                hiddenBuiltIns += hidden
            }
            .onFailure {
                SkyFart.logger.error("Failed to read ${presetsFile.name}; it is kept as ${presetsFile.name}.bak", it)
                // The next saved preset writes the file anew.
                try {
                    presetsFile.copyTo(File(presetsFile.path + ".bak"), overwrite = true)
                } catch (e: IOException) {
                    SkyFart.logger.error("Failed to copy ${presetsFile.name}", e)
                }
            }
    }

    /**
     * The presets and the deleted built-in ones in [text]. Empty text holds none, entries that are not a preset are
     * skipped. Throws if [text] is not a JSON object at all.
     */
    internal fun readPresets(text: String): Pair<Map<String, Values>, Set<String>> {
        val presets = linkedMapOf<String, Values>()
        val hidden = linkedSetOf<String>()
        // Blank text parses to JSON null.
        val root = JsonParser.parseString(text).takeUnless { it.isJsonNull } ?: return presets to hidden
        for ((name, value) in root.asJsonObject.entrySet()) {
            if (name == HIDDEN_KEY) {
                if (value.isJsonArray) value.asJsonArray.filter { it.isJsonPrimitive }.mapTo(hidden) { it.asString.lowercase() }
                continue
            }
            if (!value.isJsonObject) continue
            runCatching { gson.fromJson(value, Values::class.java) }
                .onSuccess { preset -> if (preset != null) presets[name.lowercase()] = preset }
                .onFailure { SkyFart.logger.warn("Skipped the broken animation preset \"$name\"", it) }
        }
        return presets to hidden
    }

    private fun writeSaved() {
        runCatching {
            presetsFile.parentFile.mkdirs()
            val json = gson.toJsonTree(saved).asJsonObject
            if (hiddenBuiltIns.isNotEmpty()) json.add(HIDDEN_KEY, gson.toJsonTree(hiddenBuiltIns.toList()))
            presetsFile.writeText(gson.toJson(json))
        }.onFailure { SkyFart.logger.error("Failed to write ${presetsFile.name}", it) }
    }

    // --- clipboard strings

    fun encode(values: Values = current()): String = Base64.getEncoder().encodeToString(Gson().toJson(values).toByteArray())

    /** Reads a SkyFart string or a DulkirMod `/animations export` string. */
    fun decode(text: String): Values? = runCatching {
        val json = JsonParser.parseString(String(Base64.getDecoder().decode(text.trim()))).asJsonObject
        if (json.has("posX") || json.has("swingDuration")) fromDulkir(json) else Gson().fromJson(json, Values::class.java)
    }.getOrNull()

    private fun fromDulkir(json: JsonObject): Values {
        fun float(key: String, default: Float) = json.get(key)?.asFloat ?: default
        val scale = float("scale", 1f)
        // DulkirMod stores positions in hundredths and the swing as a duration in ticks (6 is vanilla).
        val duration = float("swingDuration", 6f).coerceAtLeast(1f)
        return Values(
            x = float("posX", 0f) / 100f, y = float("posY", 0f) / 100f, z = float("posZ", 0f) / 100f,
            rotX = float("rotX", 0f), rotY = float("rotY", 0f), rotZ = float("rotZ", 0f),
            scaleX = scale, scaleY = scale, scaleZ = scale,
            swingSpeed = ((6f / duration) * 20).roundToInt() / 20f,
            noReequip = json.get("cancelReEquip")?.asBoolean ?: false,
            noDrinkRotation = json.get("rotationlessDrink")?.asBoolean ?: false,
        )
    }

    fun export() {
        mc.keyboardHandler.clipboard = encode()
        modMessage("§fCopied your animation settings to the clipboard.")
    }

    fun import() {
        val values = decode(mc.keyboardHandler.clipboard)
            ?: return modMessage("§7The clipboard doesn't hold an animation string. Copy one and try again.")
        applyValues(values.clamped())
        modMessage("§fImported animation settings from the clipboard.")
    }

    private fun Values.clamped() = copy(
        x = x.coerceIn(-1.5f, 1.5f), y = y.coerceIn(-1.5f, 1.5f), z = z.coerceIn(-1.5f, 1.5f),
        rotX = rotX.coerceIn(-180f, 180f), rotY = rotY.coerceIn(-180f, 180f), rotZ = rotZ.coerceIn(-180f, 180f),
        scaleX = scaleX.coerceIn(0.1f, 2f), scaleY = scaleY.coerceIn(0.1f, 2f), scaleZ = scaleZ.coerceIn(0.1f, 2f),
        swingSpeed = swingSpeed.coerceIn(0.25f, 3f),
    )

    // --- hooks

    /** The equip dip ("inverse arm height"): 0 keeps the item fully raised. */
    @JvmStatic
    fun armHeight(vanilla: Float): Float = if (active && noReequip) 0f else vanilla

    /** The attack-strength dip the renderer eases toward each tick: 1 means none. */
    @JvmStatic
    fun swapScale(vanilla: Float): Float = if (active && noReequip) 1f else vanilla

    @JvmStatic
    fun noDrinkRotation(): Boolean = active && noDrinkRotation

    /**
     * Swing duration in ticks for [entity]; only the local player's swing changes. [base] is the item's own
     * duration before Haste and Mining Fatigue, used instead of [vanilla] with Ignore Haste.
     */
    @JvmStatic
    fun swingDuration(entity: LivingEntity, vanilla: Int, base: Int): Int {
        if (!active || entity !== mc.player) return vanilla
        val duration = if (ignoreHaste) base else vanilla
        if (swingSpeed == 1f) return duration
        return (duration / swingSpeed).roundToInt().coerceAtLeast(1)
    }

    /** Applied right after vanilla places the arm, before the swing: moves and turns the item. */
    @JvmStatic
    fun transform(poseStack: PoseStack, arm: HumanoidArm) {
        if (!active) return
        val player = mc.player ?: return
        val mainArm = arm == player.mainArm
        if (!mainArm && !offHand) return
        val invert = if (arm == HumanoidArm.RIGHT) 1f else -1f

        poseStack.translate(offsetX * invert, offsetY, offsetZ)
        if (rotationX != 0f) poseStack.rotate(Axis.XP, rotationX)
        if (rotationY != 0f) poseStack.rotate(Axis.YP, rotationY * invert)
        if (rotationZ != 0f) poseStack.rotate(Axis.ZP, rotationZ * invert)

        if (mainArm && blocking()) {
            // The 1.8 sword block pose, in the modern first-person item space.
            poseStack.translate(invert * -0.14142136f, 0.08f, 0.14142136f)
            poseStack.rotate(Axis.XP, -102.25f)
            poseStack.rotate(Axis.YP, invert * 13.365f)
            poseStack.rotate(Axis.ZP, invert * 78.05f)
        }
    }

    /** Applied right before the item is drawn, after the swing: resizes the item around its own origin. */
    @JvmStatic
    fun scaleItem(poseStack: PoseStack, mainHand: Boolean) {
        if (!active || (!mainHand && !offHand)) return
        if (scaleX != 1f || scaleY != 1f || scaleZ != 1f) poseStack.scale(scaleX, scaleY, scaleZ)
    }

    private fun blocking(): Boolean {
        if (!blockAnimation || mc.gui.screen() != null) return false
        val player = mc.player ?: return false
        return mc.options.keyUse.isDown && player.mainHandItem.`is`(ItemTags.SWORDS)
    }

    private fun PoseStack.rotate(axis: Axis, degrees: Float) = mulPose(Matrix4f().rotation(axis.rotationDegrees(degrees)))
}
