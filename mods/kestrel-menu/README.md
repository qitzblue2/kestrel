# Kestrel Menu

An in-game menu for Fabric. Press **Right Shift** in a world to open it. Each feature has a big ON/OFF button, and the gear opens its options.

| Group | Features |
| --- | --- |
| HUD | FPS, CPS, Coordinates, Armour (up and down, or side by side), Keystrokes, Clock, Potion Effects, Speed, Ping, Memory, Biome, Compass, Day Counter, Durability Alert, Reach, Combo, Session Time, Light Level, Server Address, Players Online, Item Counter (arrows, totems, pearls, golden apples, rockets), Looking At (block or creature, with health) |
| Gameplay | Zoom (hold C, scroll to zoom further), Toggle Sprint, Toggle Sneak, Waypoints (B marks where you stand; a marker is left where you die) |
| Visual | Fullbright, Clear Glass, Low Fire, Crosshair (eight shapes, or draw your own), Kestrel Screens |
| Performance | FPS Saver (fewer clouds, particles and shadows), Background FPS (fewer frames while the game is in the background) |

- **A key for every feature**: open a feature's options and press the key button, then press any key. That key now switches the feature on and off, and a small message shows which way. The keys are also under *Kestrel Menu* in Minecraft's Controls.
- **Game menu**: pressing Escape in a world opens Kestrel's game menu: Back to game, Options, Kestrel Menu, Edit HUD, Advancements, Statistics, World options (Open to LAN on 1.21.11) or Players on a server, and Save and quit or Disconnect. Beside it, a card shows how long you have played, the server's players and your ping, your position and the day, with quick switches for every feature.
- **Kestrel Screens**: Kestrel's own start screen, game menu, world list and server list replace Minecraft's. Each has a *Minecraft's screen/list* button; that choice is remembered, and Minecraft's screen then gets a small **Kestrel** button to switch back. Buttons can sit left, middle or right, with your own colours, title, background darkness and blur.
- **Draw your own crosshair**: pick *Shape: Custom* and paint squares on a 15×15 grid, mirrored if you like, with a live preview.
- **Sponsors, featured servers and tips** come from the Kestrel launcher, which writes them to `config/kestrel-menu-content.json`. The mod itself never goes online for them.
- **Every HUD item** can change text colour (or rainbow), background colour, how see-through the background is, rounded corners and shadows.
- **Menu Look** (the palette button at the top of the menu): accent and menu colour, see-through, corners, cards per row, size, animation speed, blur, click sounds and the key that opens the menu.
- **Use this look for all**: copy one HUD item's colours and background to every HUD item.
- **Edit HUD**: drag HUD items anywhere, scroll over one to resize it, and right-click to put it back.
- **Profiles**: keep different setups and switch between them. Click the active profile to rename it.
- Settings are saved in `config/kestrel-menu.json`.

## Layout

The menu is written once in `common/`. Each folder in `versions/` builds it for one Minecraft version, with small adapters for drawing, input and the mixins:

| Folder | Minecraft | Java |
| --- | --- | --- |
| `versions/26.4` | 26.4 | 25 |
| `versions/1.21.11` | 1.21.11 | 21 |

## Building

You need JDK 25 (it can also build the 1.21.11 jar).

```bash
./gradlew -p versions/26.4 build
./gradlew -p versions/1.21.11 build
```

The jars are written to `versions/<version>/build/libs/`.

`./gradlew -p versions/<version> runClientGameTest` starts the game, checks the start screen, opens a world, uses the menu and a feature key and checks them, and saves screenshots in `build/run/clientGameTest/screenshots`. With no display, 26.4 runs with `SDL_VIDEO_DRIVER=offscreen`, and 1.21.11 runs under Xvfb.

Icons come from Lucide (see `NOTICE.md`). Run `tools/make_icons.py` to render them again.
