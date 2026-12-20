# Third-party notices

SkyFart is licensed under the GNU Lesser General Public License v3.0 (see [LICENSE](LICENSE), which
builds on the GNU General Public License v3.0 in [COPYING](COPYING)). That licence covers SkyFart's own
code. The code and assets listed below come from other projects and keep their original licences.

This file is also shipped inside the mod jar as `THIRD_PARTY_NOTICES_SkyFart.md`.

## SkyBlockPV (Profile Viewer)

**Portions of this code are from the SkyBlockPv mod.**

- Project: [meowdding/skyblock-pv](https://github.com/meowdding/skyblock-pv) by Owdding (Meowdding)
- Licence: SkyBlockPv License v1.1, full text in [LICENSE_SkyBlockPv.md](LICENSE_SkyBlockPv.md) (shipped in the jar):
  MIT with an attribution requirement for code, and Creative Commons Attribution 4.0 International
  ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)) for everything else.
- Use: the codebase of SkyFart's Profile Viewer. It was first changed into a mod of its own, SkyFart Profile Viewer
  (SF PV, by xeloh), and then merged into SkyFart.
  - Code, under that licence: `src/main/kotlin/me/owdding`, `src/main/java/me/owdding`, `src/main/resources/repo`,
    `buildSrc`, and parts of `build.gradle.kts`, `settings.gradle.kts` and `stonecutter.gradle.kts`.
  - Other files, under CC BY 4.0: `src/lang`, and `src/main/resources/assets/skyblock-pv` except the NotEnoughUpdates
    textures below. Some are changed from the originals, such as the language files.
  - xeloh's changes to these files are under the same terms as the files.

## NotEnoughUpdates (Profile Viewer)

- Project: [NotEnoughUpdates/NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates)
- Licence: GNU Lesser General Public License v3.0 or later ([LICENSE](LICENSE), [COPYING](COPYING)),
  Copyright (C) 2022 NotEnoughUpdates contributors (Moulberry and others)
- Use: the Profile Viewer's design, page layouts and textures
  (`src/main/resources/assets/skyblock-pv/textures/gui/neu`).
- `src/main/resources/repo/skyblock_xp.json` is made from the NotEnoughUpdates item repository (MIT, see below and
  `src/main/resources/repo/NOTICE.txt`).

SkyFart is not affiliated with or endorsed by the SkyBlockPV or NotEnoughUpdates teams, or by Hypixel.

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
  - `utils/render/WorldRenderer.kt` — world boxes (wireframes and fills, with or without the depth test) from
    Odin's `RenderUtils`, `CustomRenderType`, `CustomRenderPipelines` and `NoDepthFeatureRenderer`, without the
    26.3-only order-independent-transparency pipelines so it also runs on 26.2.
  - `features/impl/render/EtherwarpDisplay.kt` — Odin's Etherwarp module: the Etherwarp item check, distance
    (57 + Tuned Transmission), eye heights, the voxel ray walk (credited by Odin to Bloom) and the block rules for
    a valid landing spot. SkyFart adds the Etherwarp key option and the instant sound.
  - `features/impl/render/HidePlayers.kt` — Odin's HidePlayers: only real players (UUID version 4) are hidden,
    within a distance or all of them (the spawn, bobber, dungeon and Kuudra rules are SkyFart's).
  - `features/impl/render/NoDeathAnimation.kt` — from Odin's RenderOptimizer: dying mobs are not drawn, and
    neither is the tag of a dying mob (the armor stand with the next entity id). The 0❤ tag check is SkyFart's.
    It is now the *Death Animation* section of the Clean Mobs module.
  - `features/impl/hud/MaskTimers.kt` (Odin's Invincibility Timer, without its party messages) and `QuiverDisplay.kt`.
  - `features/impl/render/PlayerSize.kt` — Odin's player size scale, by way of LayBalt-QOL (see below).
  - `features/impl/inventory/NoCursorReset.kt` and the No Cursor Reset hooks in
    `mixin/MouseHandlerMixin.java` (`src/main/java/com/skyfart`) — Odin's No Cursor Reset module and mouse mixin
    (the container grace window is SkyFart's).
  - `features/impl/inventory/SlotBinding.kt` — bind and swap logic of Odin's SlotBinds (drawing rewritten).
  - `features/impl/inventory/WardrobeKeybinds.kt` — menu titles and slot layouts of Odin's WardrobeKeybinds
    and LoadoutKeybinds.
  - `features/impl/chat/ChatCommands.kt` — from Odin's ChatCommands: the chat channels, most trigger names, the
    8-ball answers and the end-of-run downtime reminder. The rate limits, answer queue, whitelist,
    `!pb`, `!cata`, `!pmute` and `!disband` are SkyFart's.
  - `utils/skyblock/PartyTracker.kt` — the party messages followed by Odin's PartyUtils.
  - `utils/skyblock/DungeonStats.kt` — the Hypixel profile fields and the Catacombs level table from Odin's
    HypixelData and utilities. SkyFart asks the official Hypixel API directly and not Odin's server.
  - Dungeons and Kuudra (shown to you only: party messages, websockets and automatic clicks are left out):
    - `features/impl/dungeon` except the files named under LayBalt-QOL below: the map and room scanning, Score
      Calculator, splits, Room Clear, Secret Clicked, Dungeon Waypoints, starred mobs and teammates, doors and keys,
      Blood Camp, Mimic, Mage Beam, Ragnarock Alerts, Puzzle HUD and solvers, Leap Menu, and in `boss` the Livid Solver,
      Spirit Bear, Terracotta Timer, Tick Timers, relics, Simon Says, Arrow Align, Arrows Device, terminal modules,
      the Terminal Simulator (boards, start menu, pretended ping), Melody progress and Wither Dragons.
    - `features/impl/kuudra`: splits, Kuudra info, Supply Helper, Pearl Waypoints, Pre-Spot Alert, Build Helper, Fresh
      Tools, Remove Perks, Vesuvius and the profit tracker.
    - `events`, `mixin/events`, `utils/handlers`, `utils/skyblock` (dungeon, Kuudra, location and split tracking),
      `utils/render/WorldDraw.kt` and other helpers in `utils`, as marked at the top of each file.
    - Data: `assets/skyfart/rooms.json`, `assets/skyfart/puzzles` and `assets/skyfart/map`.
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

- Not from Odin: the copy of Odin used as a reference has no nickname feature, so SkyFart's nicknames
  (`features/impl/misc/Nicknames.kt`, `SharedNicks.kt`, `features/impl/render/Nicknaming.kt`,
  `utils/skyblock/SocialLists.kt`, `mixin/StringDecomposerMixin.java`), Streamer Mode (`features/impl/misc/Streamer*.kt`), its update checker
  (`utils/UpdateChecker.kt`) and the item customizer (`features/impl/customize/*`) are SkyFart's own code,
  written for 26.x. The ClickGUI section headers (`SectionSetting`) and dedicated menus follow the ported
  ClickGUI's look.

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
  - Etherwarp Display's *Etherwarp Sound*: playing the Etherwarp sound client-side the moment you click and
    dropping the server's copy, as LayBalt-QOL's Zero-Ping Sound does (rewritten in SkyFart's own code).
  - Batch 3 hook points, rewritten in SkyFart's own code: which 26.x methods to hook for Fullbright (raising
    the lightmap's ambient light in `Lightmap.render`, `mixin/LightmapMixin.java`), the crosshair
    (`Hud.extractCrosshair`), the fire and water overlays (`ScreenEffectRenderer.submitFire` / `submitWater`),
    custom FOV (`Camera.calculateFov`) and client particles (`ClientLevel.doAddParticle`).
  - Phase B ports (The Unlicense allows direct porting):
    - `features/impl/render/PlayerSize.kt` and `mixin/AvatarRendererMixin.java` — LayBalt-QOL's PlayerSize
      (itself from Odin, see below): the model scale in `AvatarRenderer.scale`. The uniform scale and the
      UI-preview switch (`mixin/GuiEntityRendererMixin.java`) are SkyFart's.
    - `features/impl/render/LavaOverlay.kt` (was `LavaToWater.kt`; the opacity is SkyFart's) and `mixin/FluidStateModelSetMixin.java` — LayBalt-QOL's
      LavaToWater: lava's fluid model swapped for water's in `FluidStateModelSet.get`, optionally tinted.
    - `features/impl/render/HitParticles.kt` and the `createParticle` hooks in `mixin/ParticleEngineMixin.java` —
      LayBalt-QOL's ParticleMultiplier (drop/copy chance and resize when a particle is created), limited to the
      crit and sharpness particles.
    - `features/impl/render/HidePlayers.kt` — the real-player check and distance rule as in LayBalt-QOL's and
      Odin's HidePlayers.
    - Where LayBalt-QOL's Item Animations hooks the held item (`submitArmWithItem` before the item is drawn), used
      for the Item Animations scale in `mixin/HeldItemRendererMixin.java`.
  - Farm Keys Toggler (`features/impl/misc/FarmKeys.kt`): the idea of separate attack and jump keys for farming is
    that of LayBalt-QOL's Farm Keys, which comes from [OdinClient](https://github.com/skies-starred/OdinClient)
    (BSD-3-Clause). No code of either is used: they rebind Minecraft's keys, SkyFart leaves the key binds alone and
    holds back a key's normal action while its own is active (`mixin/KeyMappingMixin.java`).
  - Dungeons, rewritten in SkyFart's own code (`features/impl/dungeon`):
    - `SecretHitboxes.kt` and `assets/skyfart/secrets.json`: the secret positions per room, from its `rooms-modern.json`.
    - `InvisibleMobs.kt` (client edition only), `boss/ThornFight.kt`, `boss/MaxorCrystals.kt`, the boxes of `boss/TerminalsStatus.kt`, `boss/WithersEsp.kt` and the
      relic spawn timer in `boss/KingRelics.kt`: how the mobs, items and phases are recognized.
    - `boss/IHateDiorite.kt` (the pillars; its color options came to LayBalt-QOL from OdinClient, BSD-3-Clause, Copyright (c)
      2026, Starred), `boss/I4Helper.kt` and `boss/SharpShooter.kt` (aim points and prediction), and `boss/RelicHelper.kt` (the
      passive part of M7 Relics, itself partly from Odin; cauldrons in `boss/KingRelic.kt` from Odin).
    - `boss/TerminalSimulator.kt` and `dev/MockMenus.kt`: the Melody timing in the simulator (the pause after a wrong
      click and in a new row).
    - Blood Camp and Leap Menu details. Much of this came to LayBalt-QOL from
      [NoammAddons](https://github.com/Noamm9/NoammAddons) (CC0-1.0).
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

## IQAddons

- Project: [pehenrii/IQ](https://github.com/pehenrii/IQ)
- Licence: Apache License 2.0, full text in [LICENSE_Apache-2.0.txt](LICENSE_Apache-2.0.txt) (shipped in the jar). It has no NOTICE file.
- Use: parts of these Kuudra modules (`src/main/kotlin/com/skyfart/features/impl/kuudra`), changed: rewritten in Kotlin,
  and shown to you only instead of in party chat.
  - `KuudraWaypoints.kt`: the skip and DPS spots. `StunTimer.kt`: the pod and stomach positions.
  - `KuudraDirection.kt`: which position is which side. `KuudraNametags.kt`: which name tags to hide.
  - `SupplyProgress.kt`: reading the progress from the title. `ChestCap.kt`: counting chests and reading Vesuvius.
  - `KuudraAlerts.kt`: the Mana Drain message and the blocks that announce a tentacle.

## VolcAddons

- Project: [zhenga8533/VolcAddons](https://github.com/zhenga8533/VolcAddons)
- Licence: MIT, full text below
- Use: in `src/main/kotlin/com/skyfart/features/impl/kuudra`, the dropship check in `KuudraAlerts.kt` and the idea of the
  missing key warning in `KuudraKeys.kt`.

```
MIT License

Copyright (c) 2023 Allen Zheng

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## dtMap

- Project: [ricedotwho/dtMap](https://github.com/ricedotwho/dtMap)
- Licence: BSD-3-Clause, Copyright (c) 2026, rice.who (full text below)
- Use: only in the client edition (see *Editions* in `README.md`), the Dungeon Map's prediction of unopened 1x1 rooms
  (`SpecialColumn.kt`). SkyFart's copy is ported from Odin's file of the same name;
  LayBalt-QOL's version of it credits dtMap, so it is credited here too.

```
BSD 3-Clause License

Copyright (c) 2026, rice.who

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

## coleweight

- Project: coleweight, a ChatTriggers module by Ninjune
- Licence: MIT, Copyright (c) 2022 Ninjune
- Use: reference while making Farm Keys Toggler. The version looked at has no key override, so none
  of its code is included; it is credited here as thanks.

## DulkirMod-Fabric

- Project: [inglettronald/DulkirMod-Fabric](https://github.com/inglettronald/DulkirMod-Fabric)
- Licence: Mozilla Public License 2.0 (https://mozilla.org/MPL/2.0/)
- Ported code (Phase A). MPL-2.0 is a file-level licence: the files below contain code adapted from
  DulkirMod-Fabric, carry the MPL-2.0 notice at their top and stay available under MPL-2.0. MPL-2.0 allows them
  to be combined with the rest of SkyFart, which is LGPL-3.0. Paths are under `src/main/kotlin/com/skyfart`
  unless noted.
  - `features/impl/render/ItemAnimations.kt`, `commands/AnimationsCommand.kt`, and `mixin/HeldItemRendererMixin.java`
    / `HeldItemTickMixin.java` (`src/main/java/com/skyfart`) — DulkirMod's held item animations: the item
    position/rotation/scale transform, cancel re-equip, rotationless drink, and `/animations import|export` as
    Base64 JSON on the clipboard (DulkirMod strings can be imported). SkyFart adds X/Y/Z scale, swing speed as a
    swing duration hook, the sword block pose, named presets and the off hand.
  - `features/impl/render/BlockOutline.kt` — DulkirMod's Custom Block Outline (cancel vanilla's outline in
    `BEFORE_BLOCK_OUTLINE` and redraw it). SkyFart adds the fill and draws each part of the block's shape.
  - `features/impl/render/SlayerHelper.kt` and `utils/skyblock/SlayerTracker.kt` — DulkirMod's MiniBossHighlight
    (miniboss names and box sizes), BossTimer (spawn-to-kill time) and slayer detection (the sidebar quest line,
    the boss spawn sound, the quest complete/failed chat lines). SkyFart's spawn alert watches name tags instead.
  - `features/impl/render/BlazeSlayer.kt` — DulkirMod's Demonlord feature (hide particles and small fireballs while
    in the boss, attunement colors and box). SkyFart hides fireballs from drawing instead of removing them.
  - `features/impl/render/DamageSplash.kt` — DulkirMod's DamageNumbers (hide or rename the damage armor stands,
    crit color cycle). SkyFart's shortening keeps two decimals and also covers normal hits.
  - The Etherwarp Display's module idea and target box (`EtherwarpHighlight`); its code is Odin's (see Odin).
- Ideas only, with no code taken: Inventory Scale (scale container screens on their own, shrink their layout
  size and map the mouse into the scaled space; `features/impl/inventory/InventoryScale.kt`, `ScreenMixin`,
  `GuiMixin`, `MouseHandlerMixin`, `GuiGraphicsExtractorMixin`), Cooldown Display (show ability cooldowns as the item's
  durability bar, by hooking `Item.isBarVisible` / `getBarWidth`; SkyFart reads the cooldown from the item's
  lore and Hypixel's chat messages instead of DulkirMod's per-item sound table) and hiding large explosion
  particles and lightning (DulkirMod removes lightning entities; SkyFart only skips drawing them).

## Patcher

- Project: [Sk1erLLC/Patcher](https://github.com/Sk1erLLC/Patcher)
- Licence: CC BY-NC-SA 4.0
- Use: looked at as the idea behind Replace Roman Numerals. No Patcher code or text is used; SkyFart's
  numeral converter (`utils/RomanNumerals.kt`) is its own implementation.
  Also the idea behind removing the nausea effect (Camera Utils) and Fullbright; no Patcher code is used for either.
- Reconnect (`features/impl/misc/Reconnect.kt`, `features/impl/misc/DisconnectScreen.kt`,
  `mixin/ConnectScreenMixin.java`, `mixin/DisconnectedScreenMixin.java`, `mixin/PauseScreenMixin.java`), clean-room:
  only the ideas of a reconnect button on the disconnect screen and of a disconnect confirmation on the pause screen are
  Patcher's. The code was written from scratch against Minecraft 26.x and the screen is Minecraft's own `ConfirmScreen`;
  no Patcher code, text or assets are used.
- Phase B, clean-room: Patcher was read only for feature ideas and which vanilla methods to hook, never copied.
  Clean Projectiles (your projectiles hidden for their first ticks, grounded and stuck arrows), Disable Glint &
  Skulls, Clean View (breaking particles, potion swirls around the camera), the Sound Mixer with Unfocused
  Sounds, and Borderless Fullscreen are SkyFart's own Kotlin and Java, written for Minecraft 26.x's renderer,
  particle engine, sound engine and window code, with no Patcher code, text or regexes.
  Clean Projectiles, Disable Glint & Skulls and Hide World Effects are now sections of the Clean View module.

## BloomModule

- Use: read only for feature logic, vanilla hook locations and design ideas, never copied. Hide Mob Nametags (which
  armor stand tags count as mob tags), No Death Animation (0❤ tags) and Disable Glint & Skulls are SkyFart's own
  code; the tag checks (`❤`, `[Lv..]`, and the 0 health pattern) are SkyFart's own regexes.
  Hide Mob Nametags and No Death Animation are now the sections of the Clean Mobs module.
  Also read for which party chat commands players use (Chat Commands); no code or pattern was taken.

## NwjnAddons

- Licence: GNU GPL-3.0
- Use: read only for which party chat commands players use (Chat Commands). No code or regexes are used, so SkyFart
  stays under LGPL-3.0.

## DankersSkyblockMod

- Project: [bowser0000/SkyblockMod](https://github.com/bowser0000/SkyblockMod)
- Licence: GNU GPL-3.0
- Use: read only for the idea of Drill Fix (a drill's fuel updates interrupt mining). That mod cancels inventory
  packets; SkyFart's Drill Fix (`features/impl/misc/MiningFixes.kt`, `mixin/HeldItemTickMixin.java`,
  `mixin/MultiPlayerGameModeMixin.java`) compares the tool's SkyBlock UUID instead and is its own code.

## NotEnoughUpdates (Inventory Buttons)

- Project: [NotEnoughUpdates/NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates)
- Licence: LGPL-3.0-or-later
- Use: the idea of command buttons around the inventory (Inventory Buttons), the positions of the buttons next to the menu
  and the way they are edited. SkyFart's version was written from scratch; no NotEnoughUpdates code, text or assets are
  used for it.

## NotEnoughUpdates item repository

- Project: [NotEnoughUpdates/NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)
- Licence: MIT, Copyright (c) 2020 Moulberry (full text below)
- Use, both for the item customizer and reduced to what SkyFart needs:
  - `assets/skyfart/dyes.json`, the SkyBlock dyes: their names, head texture hashes (from the dye item files) and
    colors (from `constants/dyes.json`).
  - `assets/skyfart/skyblock_items.tsv`, the looks of SkyBlock items, from the files in `items`: SkyBlock id, vanilla
    item (old item ids converted to current ones), head texture hash, leather color and item model.

```
MIT License

Copyright (c) 2020 Moulberry

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## SkytilsMod

- Project: [Skytils/SkytilsMod](https://github.com/Skytils/SkytilsMod)
- Licence: GNU AGPL-3.0
- Use: inspiration only for organising spam filters into categories with a switch per message type (Chat
  Bloat). No SkytilsMod code, regexes or data files are used: the Chat Bloat presets, regexes, menu and
  `/sf filter` command are SkyFart's own, so SkyFart stays under LGPL-3.0.

## Bundled libraries

- For the Profile Viewer, each an unchanged jar inside SkyFart's (with its own bundled libraries and licences):
  - [SkyBlock API](https://github.com/SkyblockAPI/SkyblockAPI), [Meowdding Lib](https://github.com/meowdding/meowdding-lib),
    [Olympus](https://github.com/terrarium-earth/Olympus), [Resourceful Lib](https://github.com/Team-Resourceful/ResourcefulLib),
    [Resourceful Config](https://github.com/Team-Resourceful/ResourcefulConfigKt) and its Kotlin extension — MIT License
  - [Text Placeholder API](https://github.com/Patbox/TextPlaceholderAPI) by Patbox — GNU LGPL v3.0

- [Jetpack Compose runtime](https://developer.android.com/jetpack/androidx/releases/compose-runtime)
  (`androidx.compose.runtime:runtime-desktop`) and its AndroidX dependencies — Apache License 2.0.
  Used as the state/recomposition engine behind the ClickGUI, as in Odin.
