# SkyFart

An open-source Hypixel SkyBlock quality-of-life mod for Fabric.

- Minecraft **26.2** and **26.3** (multi-version via [Stonecutter](https://stonecutter.kikugie.dev/))
- Fabric Loader, Fabric API, Fabric Language Kotlin, Java 25
- Licence: **LGPL-3.0** ([LICENSE](LICENSE), [COPYING](COPYING)); see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

## Usage

| Action | How |
| --- | --- |
| Open the ClickGUI | `/sf`, `/skyfart`, or the **Right Shift** keybind (change it under *Render → Click GUI → Keybind*) |
| Open the HUD editor | `/sf hud`, or *Render → Click GUI → Open HUD Editor* |
| Reset HUD positions | `/sf resethud` |
| Reset panel positions | `/sf resetgui` |
| List / add / remove command aliases | `/sf alias list`, `/sf alias add <name> <command>`, `/sf alias remove <name>` |
| List / set / clear chat macros | `/sf macro list`, `/sf macro set <slot> <text>`, `/sf macro clear <slot>` |

ClickGUI: left-click a module to toggle it, right-click to expand its settings, drag a panel header to
move it, right-click a header to collapse it, scroll inside a panel, `Ctrl+F` focuses the search bar.

HUD editor: drag elements to move them (they snap to screen edges, centres and other elements; hold
**Shift** to disable snapping), scroll or press `+`/`-` to scale, arrow keys to nudge.

Settings are saved to `config/skyfart/skyfart-config.json`. Command aliases are saved to
`config/skyfart/aliases.json` (it starts with `/dt` → `/warp dungeon_hub`).

## Features

**Chat**

- **Compact Chat**: stacks repeated messages into one line with a grey `(xN)` counter. Options: *Consecutive
  Only* (only stack onto the newest message) and *Time Window* (seconds).
- **Copy Chat**: right-click a chat line (or Ctrl + left click, or either) to copy its text without colour
  codes, as the whole message or just the clicked line. Confirms in the action bar, in chat, or silently.
- **Transparent Chat**: removes the chat line background and/or the chat input background.
- **Chat Macros**: up to 10 slots, each a keybind plus a chat message or `/command`. Edit them in the GUI or
  with `/sf macro`.
- **Command Aliases**: short commands that expand to longer ones, keeping any extra arguments
  (`/dt` → `/warp dungeon_hub`). Edit them with `/sf alias`.

**Inventory**

- **Scrollable Tooltips**: in containers, the mouse wheel scrolls the hovered item's tooltip vertically,
  Shift + wheel horizontally, and Ctrl + wheel zooms it (optional default zoom). Works with Inventory Scale.
- **Inventory Scale**: scales inventories and containers (0.5x to 2x) without changing the HUD or menu scale.
- **Container Background**: sets the opacity (0 to 100%) of the dark overlay behind containers.
- **No Cursor Reset**: keeps the cursor in place when a menu opens straight after another.
- **Tweaker**: hides the recipe book button and/or the held item name above the hotbar.

## Building

```powershell
.\gradlew.bat build
```

Jars for both Minecraft versions end up in `build/libs/`. The sources in `src/` are written against
26.3 (the active Stonecutter version); Stonecutter rewrites the few renamed imports for 26.2 (see
`stonecutter.gradle.kts`). Files that differ per version (shaders, access widener) live in
`src/versioned/<minecraft>/`.

Run the client with `.\gradlew.bat :26.3:runClient` (or `:26.2:runClient`). With the environment
variable `SKYFART_SELFTEST=1` the dev client runs a self-test instead: it audits every mixin, screenshots
the ClickGUI and HUD editor, creates a singleplayer world, checks the chat and inventory features (logged
as `[SkyFart SelfTest] PASS/FAIL`), screenshots them and quits.
