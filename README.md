# SkyFart

An open-source Hypixel SkyBlock quality-of-life mod for Fabric, with the classic NotEnoughUpdates profile viewer built in.

- Minecraft **26.2** and **26.3** (multi-version via [Stonecutter](https://stonecutter.kikugie.dev/))
- Fabric Loader, Fabric API, Fabric Language Kotlin, Java 25
- Licence: **LGPL-3.0** ([LICENSE](LICENSE), [COPYING](COPYING)); a few files adapted from DulkirMod-Fabric are
  MPL-2.0, as marked at their top, and the Profile Viewer's code and assets keep the licences of SkyBlockPV
  ([LICENSE_SkyBlockPv.md](LICENSE_SkyBlockPv.md)) and NotEnoughUpdates (LGPL-3.0). Portions of this code are from the SkyBlockPv mod. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

## Usage

| Action | How |
| --- | --- |
| Open the ClickGUI | `/sf`, `/skyfart`, or the **Right Shift** keybind (change it in `/sf gui`); only on Hypixel SkyBlock |
| Settings of the menu itself | `/sf gui` or `/sf ui`: accent color, size, keybind, chat notifications, HUD editor and the Profile Viewer's switch |
| Open your SkyBlock profile, or another player's | `/sf pv [player]` or `/pv [player]` (also `/sfpv pv`, `/sbpv pv`); only on SkyBlock |
| Profile Viewer settings | `/pv config` or `/sfpv`, or `/sf gui` → *Open Settings* |
| Open the HUD editor | `/sf hud`, or `/sf gui` → *Open HUD Editor* |
| Reset HUD positions | `/sf resethud` |
| Reset panel positions | `/sf resetgui` |
| List / add / remove command aliases | `/sf alias list`, `/sf alias <name> <command>` (or `/sf alias add ...`; a leading `/` on the name is fine: `/sf alias /b /hub`), `/sf alias remove <name>` |
| Protect / unprotect the held item | `/sf protectitem` or `/protectitem` (or the *Protect Key* over an item in a menu); `/sf protectitem list` |
| Chat Bloat menu | `/sf bloat` (or *Chat → Chat Bloat → Open Bloat Menu*, or its *Menu Key*) |
| Custom chat filters | `/sf filter "text"` (or `/sf filter add "text"`; toggles the filter if it exists, or the preset the text names or matches), `/sf filter remove "text"`, `/sf filter list`, `/sf filter clear` |
| List every command and menu (click one to type it) | `/sf help` |
| Animations & Size menu | `/sf animations` or `/animations` (or its *Menu Key*, set in the menu) |
| Sound Mixer | `/sf sounds` (or its *Mixer Key*, set in the menu) |
| Custom Crosshair menu | `/sf crosshair` |
| Dungeons menu | `/sf dungeon` (or `/sf dungeons`) |
| Kuudra menu | `/sf kuudra` (or `/sf kuudras`) |
| Terminal Simulator | `/sf terminals` (or `/sf simulator`, or the Terminal Solver card in `/sf dungeon`) |
| Inventory Buttons edit mode | `/sf buttons` (or *Inventory → Inventory Buttons → Edit Buttons*) |
| Item customizer (held item) | `/sf customize`; `/sf customize reset` (held item), `/sf customize clear all` (every item) |
| Nicknames | `/sf nick list`, `/sf nick self <nickname>`, `/sf nick <username> <nickname>`, `/sf nick remove <username\|self>` |
| Chat trigger whitelist | `/sf cmdwhitelist list`, `/sf cmdwhitelist add <player>`, `/sf cmdwhitelist remove <player>` |
| Your ping, the server's TPS, your FPS | `/ping`, `/tps`, `/fps`, or `/sf ping`, `/sf tps`, `/sf fps`; always available |
| Your personal bests | `/pb` (where to find them), `/pbdungeons [floor]` (splits of F1 to F7 and M1 to M7, terminals, puzzles, crystal, relics, dragons), `/pbkuudra [tier]` (phases of T1 to T5, fastest supply, profit); also after `/sf`, always available |
| Item animation presets | `/animations presets`, `/animations preset <name>`, `/animations save <name>`, `/animations delete <name>` |
| Share item animations | `/animations export` (copies a string), `/animations import` (applies a copied string, DulkirMod strings too), `/animations reset` |
| Changelog of the newest release | `/sf changelog` |

Every `/sf <subcommand>` runs on its own, without arguments. Missing arguments, missing quotes or an unknown
subcommand print the valid format.

ClickGUI panels: *Chat*, *Combat*, *Inventory*, *Render*, *HUD* and *Misc*. Modules with a menu of
their own (Click GUI and Profile Viewer in `/sf gui`, Animations & Size, Custom Crosshair, Sound Mixer) are not in the panels: their menu has the module's
on/off switch and every setting. The Dungeons and Kuudra modules are in `/sf dungeon` and `/sf kuudra`: tabs on the
left, and on the right one wide card per module, grouped under section titles. A click on a card shows its settings, its
switch turns the module on and shows them too. The magnifying glass at the top searches all tabs. The *Master Switch* at the bottom left
pauses everything in that menu: each module keeps its own switch (after a restart too), and turning it on again brings back
exactly the modules that were on.
Command aliases are edited with `/sf alias` only. Small related modules are grouped into one module with titled sections in
its dropdown (*Chat Tweaks*, *Storage Overlay*, *Clean View*, *Clean Mobs*, *Mining Fixes*); each section keeps its own switches.
Settings of merged and renamed modules carry over. The search bar also finds settings: `copy` finds *Chat Tweaks*.

ClickGUI: left-click a module to toggle it, right-click to expand its settings, drag a panel header to
move it, right-click a header to collapse it, scroll inside a panel, `Ctrl+F` focuses the search bar.
Double-click the value of any slider to type a number: `Enter` or a click elsewhere sets it (clamped to the
slider's range and rounded to its step), `Escape` cancels.

HUD editor: drag elements to move them (they snap to screen edges, centres and other elements; hold
**Shift** to disable snapping), scroll or press `+`/`-` to scale, arrow keys to nudge.

Settings are saved to `config/skyfart/skyfart-config.json`. Other data in `config/skyfart/`:
`aliases.json` (command aliases; it starts with `/dt` → `/warp dungeon_hub`), `protected_items.json`
(Protect Item), `animation_presets.json` (saved Item Animations presets), `chat_bloat.json` (Chat Bloat presets and custom filters), `sound_mixer.json` (Sound Mixer volumes and mutes), `slot_binds.json` (Slot Binding binds and locked slots), `custom_items.json` (item customizer), `inventory_buttons.json` (Inventory Buttons), `nicknames.json` (nicknames), `dungeon-waypoints/` (your dungeon waypoint packs), `chat_commands.json` (Chat Commands settings, trigger whitelist and, if you enter one, your Hypixel API key: do not share this file), `social_lists.json` (friends and guild members seen in chat, for the nickname filters) and `storage/<account uuid>.nbt` (Storage Overlay cache).
The Profile Viewer keeps the files of the separate mod it was: `config/skyblockpv/` (settings) and `config/sfpv/` (cache and
reminders), so nothing has to be set up again.

**Upgrading from SkyFart Profile Viewer (SF PV):** delete its jar from the `mods` folder, it is part of SkyFart now. The game does not
start with both, nor with SkyBlockPV next to SkyFart.

Updates: once per game session SkyFart asks GitHub for the latest release of the repository set as `github_repo`
in `gradle.properties` ([xeloh/SkyFart](https://github.com/xeloh/SkyFart); a plain public request with no player
data). On your first Hypixel join it prints one line with the version, a reminder that `/sf help` lists every
command and menu, and a clickable link to the GitHub page for updates and bug reports. When there is a newer
release, three lines come instead: its version, a *CLICK HERE* that opens the download page and a *CLICK HERE* that
shows its changes in the game (the same as `/sf changelog`). The message comes 10 seconds (200 ticks) after joining, after Hypixel's own join messages.

## Features

**Chat**

- **Chat Tweaks**: one module, three sections:
  - *Transparency*: removes the chat line background and/or the chat input background.
  - *Compact Chat*: stacks repeated messages into one line with a grey `(xN)` counter. Options: *Consecutive
    Only* (only stack onto the newest message) and *Time Window* (seconds).
  - *Copy Chat*: right-click a chat line (or Ctrl + left click, or either) to copy its text without colour codes,
    as the whole message or just the clicked line. Prints a short chat notice when copied (optional).
- **Command Aliases** (`/sf alias`, no ClickGUI block): short commands that expand to longer ones, keeping any extra
  arguments (`/dt` → `/warp dungeon_hub`). Always active; remove an alias to stop it.
- **Chat Bloat**: hides chat spam. Presets in four groups, each on its own switch: *Item Ability Casts &
  Cooldown/Mana Alerts* (Implosion, Molten Wave, Guided Bat, Giant's Slam, Livid Dagger and Rising Sun hits,
  ability cooldown, not enough mana, blocks in the way, item cooldown notices), *Dungeons & NPC Dialogue*
  (blessings, key/TNT/Revive Stone pickups, Mort, Oruo, essence unlocks, and boss dialogue, which is off by
  default because it carries phase cues), *Pets, Combos & Healing* (Autopet rules, kill combos, healing) and
  *Fishing, Mining & Skill Procs* (Blessing enchant, bait, Good Catch and common sea creatures, Compact,
  pickaxe abilities, profile join info). Your own filters (`/sf filter "text"`) hide every message that
  contains their text and are listed under *Custom Filters*, where they can be switched off or deleted.
  Everything is edited in the searchable `/sf bloat` menu.
- **Chat Commands** (off by default): `!` triggers your client answers in *Party Chat*, *Guild Chat* and *Direct
  Messages* (each its own switch, like every trigger):
  - Info: `!help`, `!ping`, `!tps`, `!coords` (position and zone), `!pb`/`!pr [name]` (best time on the highest
    dungeon floor), `!cata [name]` (Catacombs and class levels, secrets, PB). Without a name they are about you.
  - Party (only while you may be the party leader): `!warp`/`!w`, `!allinv`/`!allinvite`, `!pt`/`!ptme [name]`,
    `!kick <name>`, `!pmute`/`!mute`, `!disband`, `!f1`-`!f7`, `!m1`-`!m7`, `!t1`-`!t5`. Also `!inv`/`!invite <name>`
    and `!dt`/`!downtime [reason]`, which announces the downtime, shows it on screen and reminds you when the run ends.
  - Fun: `!cf`/`!coinflip`, `!dice`, `!8ball [question]`.
  - Safety: a *Cooldown* (1.5 s or more, 2 s by default) per player and per trigger, a short delay before
    every answer (the first one too), answers sent one at a time,
    *Respond To* everyone or the whitelist only, and *Protect Party* (on by default): only whitelisted
    players and you can use `!pt`, `!kick`, `!pmute` and `!disband`.
  - `!pb` and `!cata` need your own Hypixel API key from [developer.hypixel.net](https://developer.hypixel.net),
    entered in the module. Stats are fetched in the background when asked for and kept for 10 minutes.

**Combat**

- **Slayer Helper**: boxes around Slayer minibosses during a Slayer quest (depth-tested: only minibosses you
  can see get a box), a `MINIBOSS` title and sound when one spawns near you, and your boss's spawn-to-kill time
  in chat.
- **Blaze Slayer**: while your Inferno Demonlord is up, hides all particles and small fireballs; *Attunement
  Boxes* outline demons in the color of their attunement (Crystal, Ashen, Auric, Spirit).
- **Damage Splash**: hides damage numbers or shortens them (`1,250,000` → `1.25M`), set separately for crits
  and normal hits.
- **Hit Particles**: shows or hides crit and sharpness hit particles (also the ones the server sends), spawns
  more or fewer of them, resizes them and draws them all in one *Color* (white by default).

**Inventory**

- **Scrollable Tooltips**: in containers, the mouse wheel scrolls the hovered item's tooltip vertically,
  Shift + wheel horizontally, and Ctrl + wheel zooms it (optional default zoom). Works with Inventory Scale.
- **Inventory Buttons** (`/sf buttons`): buttons around and inside your inventory that run commands.
  A default layout is filled in (menus above, warps below, profile pages on the left, sacks, calendar and trades on the right).
  - `/sf buttons` opens your real inventory in edit mode: every free place shows a `+`, and items cannot be moved meanwhile.
    Click a place to edit it, drag a button onto another place to move it or swap the two, right-click to turn one on or off.
    *Done* in the top right corner or `Esc` goes back to the normal inventory.
  - The places: two rings of 8 above, 8 below and 8 on each side, the corners between them, and 13 inside the inventory
    (around your player, on and around the crafting grid; these are not in chests). Places that do not fit on the screen are left out.
  - The editor opens beside the inventory: on/off, command (`wardrobe` and `/wardrobe` both work), icon with a live preview
    (a vanilla or SkyBlock item ID, or the skin URL, texture hash or base64 value of a player head), an optional tooltip, and the
    background: *Dark Slot* or *Transparent* (only the icon; *Use for All* applies it to every button). `Tab` completes
    commands and item IDs. *Default* and *Clear* work on that one button.
  - Below that, a searchable list of common SkyBlock menus and warps; a click puts one on the place.
  - *Layouts* in the corner has *Default*, *Menus*, *Warps* and *Empty*, which replace every button; they ask for a second click.
  - The buttons sit against the edge of the menu and follow it: *Inventory Scale*, the recipe book (the left side moves
    past it), and chests of any height, where the side buttons split between the top and bottom corners. In chests with one or
    two rows, lower side buttons that would cover an upper one are left out. Potion effects move past the buttons on the right.
  - *SkyBlock Only* (on by default) hides them elsewhere. *Show in Chests* (off by default) also puts them around chest
    menus, with the Container Value panel moved beside them; the Storage Overlay grid never has them.
  - With an item on your cursor a click on a button does nothing, so the item is not dropped.
- **Inventory Scale**: scales inventories and containers (0.5x to 2x) without changing the HUD or menu scale.
- **No Cursor Reset**: keeps the cursor in place when a menu opens straight after another, including
  Hypixel's `/storage` pages, which close the menu for a tick or two first (*Grace Window*, default 250 ms).
- **Storage Overlay**: inside `/storage` and its pages, shows every Ender Chest page and Backpack you have
  opened in one scrollable dark grid, plus your inventory. Clicking a slot of the open page or your
  inventory is a normal click on it; clicking another page opens that page. Pages are cached as you view
  them. *Storage Grid* switches that part; the *Container Background* section sets the opacity (0 to 100%) of the
  dark overlay behind every inventory and container.
- **Protect Item**: stops protected items from being dropped (drop key, Q in menus, dragging out),
  sold to NPCs, put into trades or salvaged. Toggle with `/sf protectitem` (held item) or the *Protect Key*
  (hovered item in a menu, held item outside). Can also protect every starred or recombobulated item.
  `/protectitem` does the same as `/sf protectitem`. If another mod has a `/protectitem` too (LayBalt-QOL does),
  SkyFart's runs while this module is on and the other mod's while it is off.
  *Allow Trading* (off by default) lets them into player trades; the rest stays blocked.
  Protected items get a `Protected by SkyFart` line at the bottom of their tooltip. *Protect Sound*
  plays the Etherwarp sound when an item is protected or unprotected.
- **Slot Binding**: press the *Bind Key* (default `L`) over an inventory slot and then a hotbar slot to bind
  them; Shift + click either one to swap the two items in one click. Binds are drawn as white connector lines.
  *Slot Locking*: the *Lock Key* (default `K`) over any slot of your inventory locks or unlocks it. A locked
  slot's item cannot be picked up, moved, swapped (number keys, offhand key) or dropped, and the slot shows a
  small lock in its corner. A locked slot that is also bound still swaps with its partner on Shift + click.
  *Bind Sound* and *Lock Sound* play the Etherwarp sound when a bind is made or a slot is locked/unlocked.
- **Replace Roman Numerals**: shows I-XX as 1-20 in tooltips (enchantments, potion levels), item names
  (tooltips and the held item name) and the potion effects beside the inventory, each switchable. Works on
  Hypixel's lore as sent, including numerals split across text pieces or broken up by `§` colour codes.
- **Container Value**: a panel beside chests, Ender Chest pages, backpacks and sacks with the total Bazaar /
  lowest BIN value of their items and the most valuable ones. In a sack the stored amounts count, gemstones by quality; *Sacks* switches that off. Prices are fetched in the background every
  10 minutes from the public Hypixel Bazaar API and lowest-BIN data (`lb.tricked.dev`, with
  `moulberry.codes` as fallback); no player data is sent.
- **Wardrobe Keybinds**: keys for Wardrobe slots 1-18, Equipment Loadout slots 1-12, page arrows and
  unequip. They only work while that menu is already open, and each press is one click in it.

- **Profile Viewer** (`/sf pv [player]`, `/pv [player]`): NotEnoughUpdates' profile viewer for current Minecraft versions, with its window,
  tabs and page layouts, built on [SkyBlockPV](https://github.com/meowdding/skyblock-pv).
  - Pages: main page, SkyBlock XP breakdown, dungeons, extra stats, inventories, collections, pets, mining, fishing,
    bestiary, foraging, farming, museum, Chocolate Factory and Rift. Below the window: profile selector, *Open in
    SkyCrypt*, *Settings* and a player search.
  - Elsewhere: click a player's name in chat to open their profile, a chat line to open whoever joins your Party Finder
    group, a button in Hypixel's own profile menu, and *Open Pv* instead of *Statistics* on the pause screen.
    Each has its switch in `/pv config`; turning the module off removes all of them. The commands always work.
  - `/sf gui` has its switch, *Open Settings* and *View My Profile*, and a key for each (*Settings Key*, *My Profile Key*; none set).
  - Items look as they do on SkyBlock: `/sf customize` looks and *No SkyBlock Textures* are left out here.
    *Replace Roman Numerals* also covers the tiers on the collections page.
  - With *Streamer Mode* on, names are masked, the SkyBlock level is the made-up one, emblems are left out, every
    skin (yours too) is Steve or Alex, and *Open in SkyCrypt* is off, as that page shows the real name. Searches still
    look up the real player, also when you pick a `SkyblockPlayer#0001` in the search box.
  - Data: profiles come from the viewer's own proxy for Hypixel's API (*Custom API URL* in its settings replaces it), so it is sent
    the account id of the player you look up. Usernames are looked up at `playerdb.co`, and item, skill and
    currency data come from public lists.

**HUD** (move and scale the elements in `/sf hud`)

- **Performance HUD**: *FPS*, *TPS* (measured from the time updates the server sends every 20 ticks) and *Ping*,
  each with its own switch and position, with or without *Labels*. While the ping is shown, a ping request (the one
  the vanilla F3 chart uses) is sent every two seconds; until the first answer the tab-list latency is shown.
- **Coordinates**: your position.
- **SkyBlock Kick Timer**: after "You were kicked while joining that server!", "There was a problem joining
  SkyBlock, try again in a moment!" or a kick to the lobby, counts down the 60 second wait from `1:00` to
  `0:00`, with an optional chat message and an optional *Rejoin Sound* (the Etherwarp sound) when it is over.
- **Cooldown Display**: when you right-click an item whose lore has a right-click ability and a
  `Cooldown: Ns` line, its cooldown shows as a durability bar on the item that fills back up, in the *Color* you pick. Hypixel's
  "on cooldown" and "not enough mana" messages correct the timer.
- **Quiver Display**: the arrows left in your quiver and which kind you are shooting, red when there are few (*Low Arrows*).
  Shown while you hold a bow. With *Always Show* it stays, with the last known number.
  Opening the **Quiver** menu counts the arrows in it, and keeps counting as you add, remove or swap them.
- **Custom Crosshair** (`/sf crosshair`): replaces the vanilla crosshair (size, thickness, gap, center dot,
  outline; white, grey or a custom colour), with a live preview in its menu, pixel for pixel as large as in game at your GUI scale. Vanilla still decides
  when the crosshair shows and draws the attack indicator.

**Render**

- **Fullbright**: lights up dark places through the lightmap (adjustable floor), without a night vision effect.
- **Camera Utils** (was *Overlay Tweaks*; settings carry over):
  - *Disable Front Camera*: the perspective key (`F5`) only switches between first person and third person from behind.
  - *Remove Fire Overlay*, *Remove Water Overlay*, *Remove Portal Overlay*: hide the flames, the underwater texture and
    the Nether portal texture over the screen.
  - *Remove Nausea Effect*: no screen warping or texture from nausea.
  - *Remove Lava Overlay*: no dense orange fog while you are in lava.
- **Block Outline**: the outline of the block you look at in your own color (with alpha) and thickness, with an
  optional translucent fill.
- **Lava Overlay** (was *Lava to Water*; settings carry over): draws lava with the water texture, optionally tinted
  with your own color, with a *Lava Opacity* from 100% (like water) to 0% (fully clear). Clear lava still burns.
- **Etherwarp Display**: while you hold an Etherwarp item (Aspect of the Void/End with Etherwarp Merger, or the
  Etherwarp Conduit) and your Etherwarp key, shows where you will land: green if the Etherwarp works, red if not
  (outline, fill or both). The *Etherwarp Key* is your Sneak key by default (it follows
  your Sneak binding and toggle sneak); turn off *Use Sneak Key* to pick another key. *Etherwarp Sound* plays
  the Etherwarp sound the moment you click a valid spot instead of when the server answers. Display only.
- **Hide Players**: hides other players (never NPCs): all of them, those within a distance of you, near the
  world spawn or near your fishing bobber, or everyone while you are in a dungeon or Kuudra.
- **Clean View**: one module, with sections:
  - *Particles & Effects*: hides block-breaking particles, potion swirls (your own, or everyone's), large
    explosion particles and lightning bolts.
  - *Item Textures*: *No SkyBlock Textures* (off by default) disables the item textures of Hypixel's resource pack,
    so items look like their vanilla Minecraft item. Items that are only paper underneath (Abiphones, Vacuums and
    many newer items) keep their texture, and so do items customized with *Override SkyBlock Texture* off. Also a
    switch in `/sf customize`. It works on its own, whether Clean View is on or off.
  - *Glint & Skulls*: removes the enchantment glint, and optionally hides placed skulls, skulls worn by
    players and mobs, and floating skulls on armor stands. *Prevent Placing Skulls* (off by default) stops player
    heads, such as Power Orbs, from being placed as blocks. Their right-click abilities still work, and so do
    clicks on chests, doors and End Portal Frames. Minions are heads too: a chat line reminds you when you take one in
    hand. *Protected Skulls Only* limits it to items protected with Protect Item.
  - *Projectiles*: hides your own projectiles for a moment after you shoot, arrows lying in blocks, and
    arrows stuck in players.
  - *Hunger*: *Hide Hunger* (off by default) hides the hunger bar, on SkyBlock only or everywhere.
- **Clean Mobs**: one module, two sections:
  - *Name Tags*: hides mob health and level tags (and optionally custom mob names); player and NPC names stay.
  - *Death Animation*: dying mobs vanish instead of tipping over in red; hides their tags and tags showing 0❤.
- **Animations & Size** (`/sf animations`, `/animations`): one module with two parts, each with its own switch,
  both edited in the two-tab Animations & Size menu:
  - *Item Animations*: moves (X/Y/Z), rotates and scales (X/Y/Z) the first-person held item, sets your swing
    speed (*Ignore Haste* keeps it the same under Haste and Mining Fatigue), and has classic 1.7-style options:
    *No Re-equip* (no dip when switching items or after attacking), *No Drink Rotation* and *1.7 Sword Block*
    (the old block pose while the use key is held with a sword). Built-in presets: `default`, `classic`,
    `small`, `low`, `fast`, `slow`; any preset can be deleted, and *Restore Defaults* (or `/animations restore`)
    brings deleted built-in ones back. Save your own and share settings as clipboard strings.
  - *Player Size*: client-side size of player models, one uniform scale or width/height/depth (negative height
    turns the model upside down), for yourself only or all players, optionally also in the inventory preview.
    The name tag moves with the model's height, so it stays right above a shrunk or grown player.

**Dungeons** (`/sf dungeon`)

Everything in *Dungeons* and *Kuudra* only reads what the server sends and draws it for you. Nothing is clicked, typed
or sent on its own, no message goes to party chat, and hitboxes, reach and positions stay as they are. (The *Leap
Menu* passes your click on to the menu under it, once per click.) Boxes, waypoints and labels show only what is in your line of
sight: walls cover them.

- **Dungeon Map**: the map with rooms, doors and teammates.
- **Score Calculator**: live score with secrets, crypts, deaths, Mimic and Prince, with alerts at 270 and 300.
- **Dungeon Splits**: time of each part of the run, with your best times per floor (`/pbdungeons`). *Show Empty Splits* also lists the
  phases that have not started yet.
- **Room Clear**, **Secret Clicked**: a notice when a room is cleared or a secret is taken.
- **Secret Waypoints**: boxes every secret of the room you are in, in the shape of the block's real hitbox, until it is found.
- **Dungeon Waypoints**: your own waypoints and routes per room, in packs. *Import* and *Export* use the clipboard and
  read SkyFart's and Odin's format.
- **Starred Mobs & Teammates**, **Door & Key ESP**.
- **Blood Camp**, **Mimic** (Mimic, Prince and trapped chests, shown only to you), **Mage Beam**, **Ragnarock Alerts**.
- **Puzzle Solvers** (Water Board, Teleport Maze, Ice Fill, Blaze, Creeper Beams, Three Weirdos, Quiz, Boulder) and **Puzzle HUD**.
- **Mask Timers**: when Spirit Mask, Bonzo's Mask and Phoenix Pet can save you again, and how long they still protect you. A
  timer starts with Hypixel's chat message; Bonzo's Mask takes its cooldown from the lore of the mask you wear. Each has a
  switch, *Show* can leave out the ones that are ready, and *Alert When Used* is a title and a sound for you only.
- **Leap Menu**: four large teammate buttons over the Spirit Leap menu, with a *Background Color* of your choice.
- Bosses: **Thorn & Spirit ESP** and **Spirit Bear** (F4/M4), **Livid Solver** (F5/M5), **Terracotta Timer** (F6/M6).
- F7/M7: **Maxor Crystals**, **Withers ESP**, **Tick Timers**, **Terminal Solver** (colors the slots
  in the normal menu; *Prevent Misclick* ignores wrong clicks in all six terminals, so nothing is sent for
  them, while right clicks can be made in a row without waiting for the server; in Rubix a left click on a negative pane is allowed too, but it turns
  the pane the long way, so -1 takes four left clicks or one right click; a terminal that looks different than SkyFart knows it is left alone completely), **Terminal Simulator**
  (`/sf terminals`, or *Open Terminal Simulator* in the Terminal Solver card: practice all six terminals in their current layouts with random
  boards, your best times and a pretended ping, anywhere but in a dungeon run; nothing is sent), **Terminal Times**, **Terminal Titles**, **Terminals Status** (a list, and boxes with your choice of *Box Style* and *Distance* around what is still inactive; was Terminal ESP), **Melody Progress Alert**,
  **Simon Says**, **Arrow Align**, **Arrows Device**, **I4 Helper** (the Sharp Shooter device: where to aim now and where best to aim next, as blocks or
  as the spot between two blocks, and how many are done), **I Hate Diorite** (Storm's pillars as glass, in the colors of their pads or one you pick; only you see it),
  **Relic Timer**, **M7 Relic Helper** (marks the relics lying around, the cauldron for yours and a wrong one you look at; who carries and has placed
  what, with everyone's times in your chat at the end), **Wither Dragons** (timers, boxes, health, and
  *Dragon Priority*, **deprecated**: dragons no longer spawn in pairs on Hypixel, it still works if they do: *Standard* (Purple, Blue, Red, Green, Orange for Archer and Tank, Orange, Green, Red, Blue, Purple for
  Berserk, Healer and Mage), the first dragon to spawn, or *My Order*, a list you drag into place).

**Kuudra** (`/sf kuudra`)

- **Kuudra Splits**: time of each phase, with your best times per tier (T1 to T5, `/pbkuudra`), and *Show Empty Splits*.
- **Kuudra Hitbox, Hits & HP**, **Direction Alert** (T5: title, beam and arrow to the side Kuudra comes up from),
  **Hide Mob Nametags**.
- **Supply Helper**, **Supply Progress** (a bar while you pull a crate), **Pearl Waypoints**, **Skip & DPS Waypoints**,
  **Pre-Spot Alert** with *Crate Priority*: the standard calls, or your own order of crates for each pre spot.
- **Build Helper** (with *Stunner Mode*: "Go To Stun!" at the build % you choose), **Fresh Tools Alert**, **Stun Timer & Pods**.
- **Kuudra Alerts**: dropships, tentacles, and reminders for the Ragnarock Axe and to deal damage. *Mana Drain* is
  deprecated and off by default: the End Stone Sword was nerfed and works only in The End now.
- **Remove Perks**: dims or hides the perks you never buy, for *Stunner* or *DPS*, plus your own
  list (*Custom Perks*). *Prevent Misclick* ignores clicks on them.
- **Vesuvius Profit** and **Kuudra Profit Tracker**: what your chests are worth, with Bazaar and lowest BIN prices
  fetched in the background. *Use Salvaged* counts the Crimson Essence you get for salvaging, for Kuudra armor (Crimson,
  Terror, Aurora, Fervor), the Aurora Staff, the Hollow Wand and Molten Equipment only. *Kuudra Pet Level* (0 to 100) and *Kuudra Pet Rarity* give
  the pet's Crimson Essence bonus; *Pet from Profile* (off by default) reads both from your SkyBlock profile and uses what you set when that fails.
- **60-Chest Cap Alert** (10, 5 and 1 run before the cap, and on the last run) and **Remaining Kuudra Keys** (inventory
  and sack; open the sack once so it can be counted).

**Misc**

- **Nickname**: the switch and settings for nicknames (`/sf nick`, see below): *My Nickname*, *Hide Own Nametag*,
  *Hide All Nametags*, and *Recolor*: a color, gradient, bold, italic or underline for your own name. *Shared Nicks*
  (off by default) downloads a public list of published nicknames in the background, filtered by *Friends Only*,
  *Guild Only* and *Whitelist Only* if you like. See [Shared nicknames](#shared-nicknames).
  - *Streamer Mode* (off by default) shows every player as `SkyblockPlayer#0001`, `SkyblockPlayer#0002` and so on in
    chat, the tab list, the scoreboard and name tags. Your own nickname stays if you set one. Players are known once
    they were in your tab list, near you or named in chat.
    - Everybody, you included, also gets a random SkyBlock level (1 to 450) and Hypixel rank (none to MVP++) in chat,
      the tab list, name tags and item tooltips, with matching colors; the emblem between level and name is left out.
      Mob levels such as `[Lv100]` stay.
    - Other players look like Steve or Alex, without capes, in the world and in the tab list. Your own skin and those
      of NPCs stay.
    - Number, level, rank and skin stay the same for a player until you close the game.
  - Only drawing changes, so commands and copied chat use real names, and the chat history shows them again as soon as
    you turn Streamer Mode off. It does not hide what you type in the chat box, or player heads used as items. A username that is also a common word (`Diamond`) is only replaced after a rank, level or channel or
    before a colon, so that other text stays intact.
- **Tweaks** (was *Tweaker*; settings carry over):
  - *Remove Loading Screen* (off by default): the world instead of "Loading terrain..." when you change islands. You still cannot
    move until it is loaded, and the server hears that you are ready at the same moment.
  - *Borderless Fullscreen* (off by default): fullscreen as a borderless window covering the monitor, so Alt-Tab does not
    minimize the game (on 26.3 it keeps the game's own borderless mode on). Works best with *Video Settings →
    Exclusive Fullscreen: Off*.
  - *Mute Game Audio on Alt Tab* (off by default): mutes the game while its window is in the background; set *Background
    Volume* above 0% to keep some sound instead.
  - *Reconnect* (on by default): pressing *Disconnect* on the pause screen of a server asks (in Minecraft's own style)
    whether to *Leave Server* (back to the server list) or *Reconnect* (leave and join again); Escape goes back. The
    disconnect screen after a kick or timeout gets a *Reconnect* button next to *Back to Server List*. Singleplayer and
    Realms are not affected.
  - *Hide Recipe Book* (the button) and *Hide Held Item Name* (above the hotbar), both off by default.
- **Mining Fixes** (was *Drill Fix*; settings carry over): *Drill Fix*: fuel and stat updates on drills and other tools no longer reset the hand animation while mining.
  *All Items* covers everything with a SkyBlock UUID. *Keep Break Progress* (off by default) also stops such an
  update from aborting and restarting the block you are breaking; it changes which break packets are sent.
  *Gemstone Desync Fix* (on by default): glass panes next to a gemstone you mined take the shape they have for the server at once.
- **Auto Sprint**: sprints whenever you move forward, as if the sprint key were held. Toggle it in the
  ClickGUI or with its *Keybind* setting.
- **Farm Keys Toggler**: puts Attack/Destroy (*Attack / Destroy Key*) and Jump (*Jump Key*) on other keys for farming.
  They work only while you physically hold them and stop the moment you let go; nothing is held, repeated or clicked
  for you. Whatever Minecraft normally does with such a key is off meanwhile: with attack on Space, Space does not
  jump. *Only In Garden* (on by default) limits this to the SkyBlock Garden, and it never applies while a menu or the
  chat is open. Minecraft's key bind settings are not changed, so everywhere else the keys do what they always did.
- **Sound Mixer** (`/sf sounds`): a volume (0-100 %) and an on/off switch for every sound, in a searchable menu
  that lists recently heard and changed sounds (as of opening the menu or pressing *Refresh*, so rows never
  jump while you browse); sounds show readable names (`Ender Dragon Hurt`) with the raw id beside them, and the
  search matches both. Click a name to hear it.

**Menus and commands**

- **Item Customizer** (`/sf customize`): changes how the item in your hand looks, for you only (tooltips and
  the server are unaffected). Bound strictly to the item's SkyBlock UUID, so only that exact item changes;
  *Apply to All of This Type* (off by default) changes every item with the same SkyBlock id instead.
  - *Item Type* draws it as any vanilla item (`minecraft:diamond_sword`) or any of about 6,000 SkyBlock items
    (`HYPERION`, `WARDEN_HELMET`, `NECRON_CHESTPLATE`), with that item's head texture or leather color.
  - *Override SkyBlock Texture* (on by default) removes the model Hypixel's resource pack gives the item, which would
    otherwise hide the type you picked. Off shows Hypixel's texture, that of the SkyBlock item you entered if any.
    Items that are plain paper underneath switch it off by themselves.
  - *No SkyBlock Textures (All Items)* is Clean View's switch for every other item.
  - *Head Texture* makes it a player head with any skin (a base64 texture value, skin URL or texture hash).
  - *Armor Dye*, shown while you hold leather armor: all 68 SkyBlock dyes as their own icons (names on hover, with
    a search box), animated ones included, or any custom hex color.
  - `Tab` completes what you type (item ids, dye names, hex codes), again for the next match, `Shift` + `Tab` for
    the previous one; `Enter` applies.

  Shown in menus, in hand, on dropped items and on worn armor and heads. Saved items are listed at the bottom.
  *Reset Item*, *Clear All*, `/sf customize reset`.
- **Nicknames** (`/sf nick`): shows your own name, and any other player's, as a nickname of your choice in chat,
  the scoreboard, the tab list, name tags and menus; only you see it. Only whole names are replaced (a nickname
  for `Cat` leaves `Catch` alone), names match ignoring case, and `&` color codes work. Copied chat, chat
  filters and commands still see the real names.

## Shared nicknames

*Shared Nicks* reads [`shared-nicks.json`](shared-nicks.json) from this repository, at most every 30
minutes, and sends nothing about you. There is no server, so publishing is by hand: set a nickname, press *Copy My
Entry* in the Nickname settings and send the line in as a pull request or issue. Once it is merged into `nicks`,
everyone who opted in sees it. *List Address* can point at another https file in the same format:

```json
{ "version": 1, "nicks": { "Username": "&bNickname" } }
```

The friend and guild filters use what Hypixel shows in chat: open your `/fl` pages and run `/g list` once.

## Building

```powershell
.\gradlew.bat build
```

Jars for both Minecraft versions end up in `build/libs/`. The sources in `src/` are written against
26.3 (the active Stonecutter version); Stonecutter rewrites the few renamed imports for 26.2 (see
`stonecutter.gradle.kts`). The Profile Viewer's sources are in `src/main/*/me/owdding/skyblockpv`, its language files in
`src/lang`; `buildSrc` has its build tasks, one of which downloads the museum item list from Hypixel's public API, so a
clean build needs internet. Files that differ per version (shaders, access widener) live in
`src/versioned/<minecraft>/`.

Run the client with `.\gradlew.bat :26.3:runClient` (or `:26.2:runClient`). The self-test and `/sf dev` are in `src/dev`,
which is never part of the public jars: `-Pdev_tools=true` adds it to this client. With the environment
variable `SKYFART_SELFTEST=1` as well, the dev client runs a self-test instead: it audits every mixin, screenshots
the ClickGUI and HUD editor, creates a singleplayer world, checks the chat and inventory features (Batch 2
included: Roman numerals, Protect Item blocking, Container Value and Storage Overlay with client-only test
menus; the Batch 2 fixes: Roman numerals in component trees, the Protect Item tooltip line, Slot Locking;
Batch 3: kick timer, crosshair, hidden hunger, fullbright, cooldown bar, TPS and ping, hidden
explosions, lightning, nausea, fire and water overlays, Auto Sprint; logged as `[SkyFart SelfTest] PASS/FAIL`),
screenshots them and quits.

`SKYFART_SELFTEST=packets` runs the packet audit instead. It opens `/sf dungeon`, `/sf kuudra` and `/sf dev`, turns on every
Dungeons and Kuudra module with every option, goes through all pretended locations with the messages and mobs these modules
react to, and fails if SkyFart sends a single packet. It then clicks the Perk Menu and Spirit Leap menu, as test menus and
opened by the singleplayer server, makes every wrong click in every terminal and on every removed perk (*Prevent
Misclick*), clicks several right slots at once before the server answers, plays through the Terminal
Simulator, makes sure terminals with an unknown layout are left alone, and checks *Mask Outbound Actions*.
`SKYFART_SELFTEST=features` (2 minutes) checks `/sf gui`, settings carried over from merged modules, sacks, mask timers, quiver, lava, the gemstone
fix and the loading screen. The self-test is silent and leaves your mouse cursor alone, so you can use the computer meanwhile.
`SKYFART_SELFTEST=terminals` runs only the part with the menus. `SKYFART_SELFTEST=simulator` (about 10 minutes) checks the
*Master Switch*, the update notice and changelog, and plays every run, alert and item of the simulator below; `SKYFART_SELFTEST=devices` plays only the practice devices. Each `PACKETS:` line in the log is a packet, how
often it was sent and by whom.

### Editions

`.\gradlew.bat build` makes the public edition: everything in this file but the developer tools below. The build also knows `-Pedition=client` (or
`edition=client` in `gradle.properties`), which adds the folder `src/private`, if there is one, and names the jars
`SkyFart-Client-...`. Nothing in `src/main` refers to that folder: it plugs in through the `Addon` interface
(`features/Addon.kt`) and its own mixins. Settings of one edition survive a start with the other.

### Developer tools

Not in the released jars; run a dev client with `-Pdev_tools=true`. What they change in SkyFart goes through `utils/DevHooks.kt`.
`/sf dev` is for trying features without Hypixel and for seeing what SkyFart sends. Everything in it is off by default.

- **Location** (`/sf dev location f7`, `t5`, `garden`, `none`, ...): SkyFart acts as if you were on that floor, Kuudra tier or in
  the Garden. Only in singleplayer worlds; on a server your real location always counts.
- **Test Menus** (`/sf dev menu panes`, `perks`, `leap`, ...): terminals, the Perk Menu, the Spirit Leap menu and a Paid Chest as they
  look on Hypixel. They are only on your screen: a click prints what it would have sent. Singleplayer only.
- **Terminal Simulator** (`/sf dev menu simulator`): the start menu of the practice terminals, the same as from `/sf dungeon`.
- **Simulator** (`/sf dev sim f7`, `f4`, `f6`, `m4`, `m6`, `m7`, `t5`): plays a whole run in your singleplayer Overworld, phase
  by phase: chat lines, sidebar, tab list, teammates, bosses, mobs, terminals, supplies and dragons, at the coordinates they
  have on Hypixel. `/sf dev sim next` skips to the next phase. It places blocks and moves you, so the first start in a
  world only warns you. `/sf dev sim stop` (or leaving the world) puts the blocks, your position and your game mode back. Nothing of it
  counts for your best times, chest count or profit.
- **Practice devices** (`/sf dev sim devices`): Simon Says, Arrow Align and Sharp Shooter of F7, where they are on Hypixel, so the
  solvers work on them. Each one tells you your time and starts over with a new pattern; *Next Phase* goes to the next one.
  The lamps and levers of the fourth device are not included.
- **Map files**: without one, a run takes place on flat test floors. Put your own `.litematic` or `.schematic` into
  `config/skyfart/dev_schematics` (*Map Folder*) with the run in its name (`m7.litematic`, `kuudra t5.schematic`; F and M
  floors share one) and it is pasted instead. To place it exactly, add the world coordinates of its lowest corner:
  `m7@-8,0,-8.litematic`. SkyFart comes with no maps.
- **Simulate Alert** (`/sf dev alert dropship`, `prespot`, `fresh`, `manadrain`, `tentacle`, `chestcap`, `mimic`, `crystals`, `melody`,
  `dragons`, `ragnarock`): sets off one alert the way Hypixel would, and says so if its module is off. Singleplayer only.
- **Test Items** (`/sf dev item ragnarock`, `endstone`, `leap`, `hyperion`, `aotv`, `terminator`, `icespray`, `pearls`, `crystal`,
  `relic`): items with the SkyBlock ids the features look for. A right-click on the Ragnarock Axe, End Stone Sword and Infinileap
  does what Hypixel answers. Singleplayer only.
- **Log SkyFart's Packets** (`/sf dev log`): prints every packet a feature of SkyFart sends, and which feature it was. *List The
  Game's Packets Too* adds Minecraft's own to the list in the menu, without movement.
- **Mask Outbound Actions** (`/sf dev mask`): a dry run. Commands, messages, menu clicks and key presses made by SkyFart are
  stopped and printed as `[SkyFart Dev] Masked action: ...`. What you click and type yourself still works.

### Releasing

Pushing a tag that starts with `v` (`git tag v1.0.0`, then `git push origin v1.0.0`) runs
[`.github/workflows/release.yml`](.github/workflows/release.yml): it builds both Minecraft versions with the tag's version
(instead of `mod_version` in `gradle.properties`) and publishes a GitHub release with the two mod jars. Tags like
`v1.0.0-beta.1` become pre-releases.
