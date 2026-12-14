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

ClickGUI: left-click a module to toggle it, right-click to expand its settings, drag a panel header to
move it, right-click a header to collapse it, scroll inside a panel, `Ctrl+F` focuses the search bar.

HUD editor: drag elements to move them (they snap to screen edges, centres and other elements; hold
**Shift** to disable snapping), scroll or press `+`/`-` to scale, arrow keys to nudge.

Settings are saved to `config/skyfart/skyfart-config.json`.

## Building

```powershell
.\gradlew.bat build
```

Jars for both Minecraft versions end up in `build/libs/`. The sources in `src/` are written against
26.3 (the active Stonecutter version); Stonecutter rewrites the few renamed imports for 26.2 (see
`stonecutter.gradle.kts`). Files that differ per version (shaders, access widener) live in
`src/versioned/<minecraft>/`.

Run the client with `.\gradlew.bat :26.3:runClient` (or `:26.2:runClient`).
