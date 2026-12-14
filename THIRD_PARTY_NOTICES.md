# Third-party notices

SkyFart is licensed under the GNU Lesser General Public License v3.0 (see [LICENSE](LICENSE), which
builds on the GNU General Public License v3.0 in [COPYING](COPYING)). That licence covers SkyFart's own
code. The code and assets listed below come from other projects and keep their original licences.

This file is also shipped inside the mod jar as `THIRD_PARTY_NOTICES_SkyFart.md`.

## Odin

- Project: [odtheking/Odin](https://github.com/odtheking/Odin)
- Licence: BSD-3-Clause, Copyright (c) 2025, odtheking (full text below)
- Use: SkyFart's ClickGUI and HUD editor are a port of Odin's, recoloured from Odin's grey and blue to
  grey and white. Ported and adapted code (paths relative to `src/main/kotlin/com/skyfart`):
  - `ui/compose/*` — Odin's Compose-runtime UI host, layout nodes, motion and scroll state
    (`utils/ui/compose`), and `ui/Easing.kt` (`utils/ui/animations/Easing.kt`).
  - `clickgui/*` — ClickGUI screen, panels, module rows, setting rows, animations, theme, HUD layer
    and HUD manager, and the UI components (button, pill, switch, text box, tooltip, dialog, scrim,
    icon, scroll column).
  - `clickgui/settings/*` — the setting system and all setting widgets (boolean, number/slider,
    selector, dropdown, color picker, keybind, string, action, HUD, list and map settings).
  - `features/Module.kt`, `features/Category.kt`, `features/ModuleManager.kt`,
    `config/ModuleConfig.kt` — the module/category architecture and JSON config.
  - `features/impl/render/ClickGUIModule.kt` — ClickGUI settings module (update checker, telemetry
    and dungeon-specific parts removed).
  - `utils/Color.kt` — colour class and colour constants.
  - `utils/render/RoundedRect.kt`, `RoundedRectRenderer.kt`, `CustomRenderPipelines.kt`, `Scissor.kt`,
    `DrawUtils.kt` — the SDF rounded-rectangle GUI renderer.
  - `mixin/KeyMappingMixin.java` — key press hook for module keybinds.
  - `features/impl/inventory/NoCursorReset.kt` and the No Cursor Reset hooks in
    `mixin/MouseHandlerMixin.java` (`src/main/java/com/skyfart`) — Odin's No Cursor Reset module and mouse mixin
    (the container grace window is SkyFart's).
  - `features/impl/inventory/SlotBinding.kt` — bind and swap logic of Odin's SlotBinds (drawing rewritten).
  - `features/impl/inventory/WardrobeKeybinds.kt` — menu titles and slot layouts of Odin's WardrobeKeybinds
    and LoadoutKeybinds.
  - Assets: `assets/skyfart/textures/chevron.png`, `huegradient.png`, `movementicon.png`, and the
    `round_rect` shaders under `src/versioned/26.3/assets/skyfart/shaders` (the 26.2 copies are
    rewritten for 26.2's shader dialect).

```
BSD 3-Clause License

Copyright (c) 2025, odtheking

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice, this
   list of conditions and the following disclaimer.

2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.

3. Neither the name of the copyright holder nor the names of its
   contributors may be used to endorse or promote products derived from
   this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```

## LayBalt-QOL

- Project: [LayBalt/LayBalt-QOL](https://github.com/LayBalt/LayBalt-QOL)
- Licence: The Unlicense (public domain dedication, full text below)
- Use:
  - Reference for the Gradle build setup for Minecraft 26.2 (Fabric Loom, Fabric Language Kotlin, Java 25
    toolchain), and for which Minecraft 26.2 methods the Batch 1 mixins hook (recipe book button, held item
    name, mouse release, tooltip drawing).
  - Batch 2 data and container logic, adapted and rewritten in SkyFart's own code:
    - `utils/skyblock/SkyBlockItem.kt`: how the SkyBlock id, uuid and price keys are read from an item's
      custom data (pets from `petInfo`, books from `enchantments`, runes, potions).
    - `utils/skyblock/PriceService.kt` and `features/impl/inventory/ContainerValue.kt`: the price sources
      (Hypixel Bazaar, lowest-BIN data) and the lookup order, Bazaar first, then lowest BIN.
    - `features/impl/inventory/ProtectItem.kt`: which menus count as selling (a "Sell Item" button or
      "Click to buyback" lore) and salvaging, and the drop/throw cases to block.
    - `features/impl/inventory/StorageOverlay.kt` and `StorageCache.kt`: the `/storage` page model
      (Ender Chest pages 1-9, Backpacks 1-18), the menu title patterns, the overview slot layout and its
      locked-page icons, and caching page contents as NBT.
  - `utils/SuccessSound.kt`: the Hypixel Etherwarp sound (`entity.ender_dragon.hurt` at pitch 0.53968257) as
    identified by LayBalt-QOL's Etherwarp feature, used for the Kick Timer, Slot Binding and Protect Item sounds.
  - Batch 3 hook points, rewritten in SkyFart's own code: which 26.x methods to hook for Fullbright (raising
    the lightmap's ambient light in `Lightmap.render`, `mixin/LightmapMixin.java`), the crosshair
    (`Hud.extractCrosshair`), the fire and water overlays (`ScreenEffectRenderer.submitFire` / `submitWater`),
    custom FOV (`Camera.calculateFov`) and client particles (`ClientLevel.doAddParticle`).
  - No LayBalt-QOL UI, theme or rendering code is used: the Storage Overlay, Container Value panel and slot
    lock icon, crosshair and HUD elements are drawn by SkyFart. The Unlicense does not require
    attribution; it is given here as thanks.

```
This is free and unencumbered software released into the public domain.

Anyone is free to copy, modify, publish, use, compile, sell, or
distribute this software, either in source code form or as a compiled
binary, for any purpose, commercial or non-commercial, and by any
means.

In jurisdictions that recognize copyright laws, the author or authors
of this software dedicate any and all copyright interest in the
software to the public domain. We make this dedication for the benefit
of the public at large and to the detriment of our heirs and
successors. We intend this dedication to be an overt act of
relinquishment in perpetuity of all present and future rights to this
software under copyright law.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.
IN NO EVENT SHALL THE AUTHORS BE LIABLE FOR ANY CLAIM, DAMAGES OR
OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE,
ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
OTHER DEALINGS IN THE SOFTWARE.

For more information, please refer to <http://unlicense.org/>
```

## DulkirMod-Fabric

- Project: [inglettronald/DulkirMod-Fabric](https://github.com/inglettronald/DulkirMod-Fabric)
- Licence: Mozilla Public License 2.0
- Use: idea and approach for Inventory Scale (scale container screens on their own, shrink their layout
  size and map the mouse into the scaled space). No DulkirMod-Fabric source files are included; SkyFart's
  implementation (`features/impl/inventory/InventoryScale.kt`, `ScreenMixin`, `GuiMixin`, `MouseHandlerMixin`,
  `GuiGraphicsExtractorMixin`) is written for the 26.x GUI pipeline.
- Also used as ideas only, with no code taken: Cooldown Display (show ability cooldowns as the item's
  durability bar, by hooking `Item.isBarVisible` / `getBarWidth`; SkyFart reads the cooldown from the item's
  lore and Hypixel's chat messages instead of DulkirMod's per-item sound table) and hiding large explosion
  particles and lightning (DulkirMod removes lightning entities; SkyFart only skips drawing them).

## Patcher

- Project: [Sk1erLLC/Patcher](https://github.com/Sk1erLLC/Patcher)
- Licence: CC BY-NC-SA 4.0
- Use: looked at as the idea behind Replace Roman Numerals. No Patcher code or text is used; SkyFart's
  numeral converter (`utils/RomanNumerals.kt`) is its own implementation.
  Also the idea behind removing the nausea effect (Overlay Tweaks) and Fullbright; no Patcher code is used for either.

## SkytilsMod

- Project: [Skytils/SkytilsMod](https://github.com/Skytils/SkytilsMod)
- Licence: GNU AGPL-3.0
- Use: inspiration only for organising spam filters into categories with a switch per message type (Chat
  Bloat). No SkytilsMod code, regexes or data files are used: the Chat Bloat presets, regexes, menu and
  `/sf filter` command are SkyFart's own, so SkyFart stays under LGPL-3.0.

## Bundled libraries

- [Jetpack Compose runtime](https://developer.android.com/jetpack/androidx/releases/compose-runtime)
  (`androidx.compose.runtime:runtime-desktop`) and its AndroidX dependencies — Apache License 2.0.
  Used as the state/recomposition engine behind the ClickGUI, as in Odin.
