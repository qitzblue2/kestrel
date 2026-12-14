# Kestrel Launcher

A Minecraft launcher for Windows that you can make your own: themes, layout, custom CSS and plugins.

Kestrel has its own interface, written from scratch, on top of the open-source game engine from the Modrinth App.

## Features

- **Boost FPS** comes first:
  - One button on each instance adds Sodium, Lithium, FerriteCore, Entity Culling, ImmediatelyFast, More Culling, BadOptimizations, ScalableLux and Clumps from Modrinth. A mod with no build for that Minecraft version is skipped.
  - **Game speed** (Settings → Launcher) starts the game at high priority on Windows, so it gets more of the computer. You can pick Balanced or Normal instead.
- **Mod sets**: add a group of mods in one click, on the instance page or when making an instance. Besides Boost FPS there are Shaders, Maps, Handy extras, Nicer looks, Voice chat, Animations, Better sounds, Building, Inventory, See further (Distant Horizons), Replays and Controller. Admins can add more sets or hide these from the admin app.
- **Kestrel Menu**, an in-game menu for Fabric on Minecraft 26.4 and 1.21.11.
  - Press **Right Shift** in a world to open it.
  - HUD items: FPS, CPS, coordinates, armour (up and down or side by side), keystrokes, clock, potion effects, speed, ping, memory and biome. Drag them anywhere, resize them, and change their colours and backgrounds.
  - Zoom, toggle sprint and sneak, fullbright, clear glass, low fire, FPS Saver and Background FPS.
  - A crosshair with ready-made shapes, or draw your own pixel by pixel.
  - Give any feature its own key to switch it on and off.
  - Its own start, Singleplayer and Multiplayer screens. Choose Minecraft's screen once and it stays that way; the **Kestrel** button in the corner switches back.
  - Change the menu's colour, size, corners, see-through, blur, cards per row and animation speed. Profiles hold different setups.
  - It comes with the launcher. It is added to new Fabric instances, or with **Add Kestrel Menu** on an instance.
- **News and sponsors**: announcements, sponsored banners, featured servers and picks, published from the admin app. Sponsors are always labelled **Sponsored**, and nothing about players is sent to them.
- **Updates itself**: the launcher looks for a new version on GitHub Releases and installs it with one click.
- **Quiet while playing**: when a game starts, the launcher minimises and stops its animations so the game gets the computer.
- **Instances**: create Vanilla, Fabric, Quilt, Forge and NeoForge instances, or import a `.mrpack`/`.zip` modpack.
  - Each instance has its own Java, memory, launch arguments, environment variables, window size and launch hooks.
- **Content**:
  - Browse and install mods, modpacks, resource packs, shaders and data packs from Modrinth. Anything already in the instance shows as **Installed**.
  - Turn content on and off, update it, or remove it.
- **Tools**:
  - A broken-mod finder (bisect).
  - Worlds and servers with one-click join.
  - A live game log with filtering.
  - Repair, duplicate and open folder.
- **Stats**: play time per instance, loader and version.
- **Presets**: reusable sets of game settings you can apply to any instance.
- **Launcher behaviour**:
  - Close or hide on launch, and open the log on launch.
  - A system tray icon and close-to-tray.
  - Allow or block running two games at once.

## Make it yours

Everything is under **Settings**. It opens with a box for each part and a search box, so you can type "dark mode" or "memory" and go straight there.

| Section | What you can change |
| --- | --- |
| Themes | Six built-in themes, plus your own. Every colour, corner rounding, font, text size, spacing, background image (with blur, darken and see-through cards). Copy and paste themes as JSON to share them. |
| Layout | Sidebar on the left, right or top, with or without labels. Which pages appear and in what order. Recent instances in the sidebar. Home-page sections and their order. Library grid or list and card size. Start page. Animations. Quiet while playing. |
| Custom CSS | Your own stylesheet, loaded last so it can change anything. All look-and-layout settings can be copied and pasted as one backup. |
| Plugins | Add themes, stylesheets and whole pages. See below. |

Press **Ctrl K** anywhere to jump to a page, setting or instance, or to start a game.

## Plugins

A plugin is a folder inside the plugins folder (**Plugins → Open plugins folder**) with a `manifest.json`.

- It can add themes, a stylesheet and its own pages.
- Plugin pages run in a sandboxed frame, with no access to the launcher's page or its internals.
- A page talks to the launcher only through `postMessage`, and only with the permissions you allow when you turn the plugin on.

The **Plugins** page in the sidebar documents the manifest and the message API.

## Releases and automatic updates

Each push to `main` builds version `1.0.<build number>` and publishes a release on `qitzblue2/KestrelLauncher` with the launcher installer and `latest.json`. Installed launchers find it through the `kestrel-dist` Cloudflare Worker (in [`services/kestrel-dist`](services/kestrel-dist)) and offer **Update now**. New players download from `https://kestrelmc.org`.

Set this up once in this repository's **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `TAURI_SIGNING_PRIVATE_KEY` | The private key whose public half is `plugins.updater.pubkey` in `apps/app/tauri.conf.json` |
| `KESTREL_RELEASES_TOKEN` | A fine-grained token for `qitzblue2/KestrelLauncher` with **Contents: Read and write**, so the build can publish releases there |

Once the project is accepted into the [SignPath Foundation](https://signpath.org) open-source program, add the secret `SIGNPATH_API_TOKEN` and the variables `SIGNPATH_ORGANIZATION_ID`, `SIGNPATH_PROJECT_SLUG` and `SIGNPATH_POLICY_SLUG`, and the build signs each installer so Windows no longer warns. See [CODE_SIGNING_POLICY.md](CODE_SIGNING_POLICY.md).

Keep the private key safe. If it is lost, make a new pair with `pnpm --filter @kestrel/app tauri signer generate`, put the new public key in `tauri.conf.json`, and reinstall the launcher once by hand.

## Building

You need Node 24, pnpm (through Corepack), Rust, and Java 25 (for the Kestrel Menu mod).

```bash
corepack enable
pnpm install
pnpm dev      # run the launcher with live reload
pnpm build    # build an installer
pnpm ui:check # type check, lint and test the interface
```

The **Build Windows installer** GitHub Actions workflow builds the launcher on every push, and signs it through SignPath once that is set up. Until then Windows SmartScreen warns about the unsigned installer; choose **More info → Run anyway**.

| Folder | What it is |
| --- | --- |
| `apps/kestrel-ui` | The interface (Vue 3, TypeScript, plain CSS) |
| `apps/app` | The desktop shell (Tauri 2) |
| `packages/app-lib` | The game engine, from the Modrinth App, with Kestrel's additions in `state/kestrel_*.rs` |
| `mods/kestrel-menu` | The in-game menu mod (Fabric, Java). See its README. |
| `services/kestrel-dist` | The Cloudflare Worker and the website (kestrelmc.org) |

## Licence and credits

Kestrel Launcher is free software under the [GNU General Public License v3.0](https://www.gnu.org/licenses/gpl-3.0.html). It is made by **qitzblue2**.

**If you redistribute Kestrel Launcher** (as it is or changed), the GPL lets you,
but you must also, as allowed by section 7 of that licence: name the original
project and repository, "Kestrel Launcher" by qitzblue2
(<https://github.com/qitzblue2/kestrel>), somewhere people can see it; keep the
[`NOTICE`](NOTICE) file; and mark a changed version clearly as changed. See
[`NOTICE`](NOTICE) for the exact terms.

- The engine in `packages/` and the desktop shell in `apps/app` come from the [Modrinth App](https://github.com/modrinth/code) by Rinth, Inc., which is also GPL-3.0.
- The feature set was inspired by [OneLauncher](https://github.com/Polyfrost/OneLauncher).
- Kestrel Menu's icons come from [Lucide](https://lucide.dev) (ISC licence).

Free Windows code signing is provided by [SignPath.io](https://signpath.io), certificate by the [SignPath Foundation](https://signpath.org).

Kestrel is not made by or affiliated with Modrinth, Polyfrost, Mojang or Microsoft. Minecraft is a trademark of Mojang. Kestrel does not send usage data anywhere; see the [privacy policy](https://kestrelmc.org/privacy).
