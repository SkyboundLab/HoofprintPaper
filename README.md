# HoofprintPaper

Paper-side support for [Hoofprint](https://github.com/HestiMae/hoofprint) (the Fabric client map mod) and a [Squaremap](https://github.com/jpenilla/squaremap) web-map addon, targeting **Paper 26.3**.

Hoofprint is client-only and renders markers from [Surveyor](https://github.com/Sisby-folk/surveyor) landmarks. Rather than porting Hoofprint to the server, this project provides:

- **HoofprintPaper** — a bridge that speaks Surveyor's landmark protocol (`surveyor:*` plugin channels) so players running Surveyor + Hoofprint can see and share server markers in-game.
- **HoofprintSquaremap** — an addon that displays the same markers as a live layer on the Squaremap web map.

## Requirements

- Paper **26.3**
- [Squaremap](https://github.com/jpenilla/squaremap) **1.4.3+** (only for the `HoofprintSquaremap` addon)

## Installation

1. Place `HoofprintPaper-1.0.0.jar` in your server's `plugins/` directory.
2. *(Optional)* Place `HoofprintSquaremap-1.0.0.jar` in `plugins/` alongside Squaremap to enable the web-map layer.
3. Restart the server.

Markers are stored in `plugins/HoofprintPaper/markers.yml` and are served to Surveyor clients on join and whenever they change.

## Commands

Command: `/hmarker` (alias: `/hm`)

| Command | Who | Description |
|---|---|---|
| `/hmarker add <name> [style]` | Player (op) | Create a marker at your current location |
| `/hmarker addat <name> <x> <y> <z> [world] [style]` | Op / console | Create a marker at specific coordinates |
| `/hmarker remove <id>` | Op | Remove a marker by full id (`hoofprintpaper:spawn`) or bare path (`spawn`) |
| `/hmarker list [world]` | Anyone | List markers (optionally filtered by world) |
| `/hmarker reload` | Op | Reload `markers.yml` from disk |
| `/hmarker debug` | Op | Show bridge state (marker count, connected Surveyor clients, config) |

**Notes:**
- `style` can be a color (`red`, `#FF0000`, or a decimal value) or an item id (`compass`, `minecraft:compass`). Item styles render as item icons in Hoofprint instead of colored banners.
- Names containing spaces must be quoted: `/hmarker addat "Nether Hub" 50 70 30 the_nether`
- `world` accepts a dimension id (`minecraft:the_nether`), a bare name (`the_nether`), or a Bukkit world name (`world_the_nether`).

### Permissions

| Permission | Description |
|---|---|
| `hoofprintpaper.marker.admin` | Add, remove, reload, and debug markers |
| `hoofprintpaper.marker.view` | List markers |

Server operators bypass permission checks.

## Configuration

`plugins/HoofprintPaper/config.yml`:

```yaml
position-ticks: 20            # How often player positions are re-broadcast
share-player-waypoints: true  # Share players' own waypoints with others
share-player-positions: true  # Show live player positions in Hoofprint
debug-packets: false          # Log every Surveyor packet for debugging
```

Player waypoints are markers owned by a player (created when a Surveyor client sends its own landmarks). They are only visible to others when `share-player-waypoints` is enabled, and only the owner (or an admin) can edit them. The Squaremap layer follows the same visibility rules.

## How it works

- **Bridge (`HoofprintPaper`)** — Registers the `surveyor:*` plugin channels, tracks which online players are Surveyor clients, broadcasts player position updates so Hoofprint can render live player dots, and responds to landmark sync requests with diffs (sending missing landmarks, removing stale ones, and requesting unknown client landmarks). Landmark payloads are NBT-encoded using Mojang's DFU codecs vendored from Surveyor (see [`NOTICE.md`](NOTICE.md)).
- **Addon (`HoofprintSquaremap`)** — Registers a "Hoofprint Markers" layer per Squaremap-enabled world and keeps it in sync with the bridge's marker store via the ServicesManager API. Markers are rendered as filled circles using the marker color, with the name as a tooltip and coordinates in the click popup.

**Scope:** Landmarks and player positions only. Terrain and structure synchronization are out of scope.

## Building from source

**Requirements:** JDK 25 and Gradle 9.7+.

The bridge compiles against `paper-api` and Mojang-mapped NMS jars vendored under `libs/nms-26.3/` (the vanilla server jar and its libraries from a paperweight `runCodebook` run). These jars are **not included** in the source distribution — generate them with paperweight's userdev setup on a machine with sufficient memory, or copy them from an existing build.

```bash
./gradlew :bridge:test :bridge:jar :squaremap-addon:jar
```

Output jars:
- `bridge/build/libs/HoofprintPaper-<version>.jar`
- `squaremap-addon/build/libs/HoofprintSquaremap-<version>.jar`

## License & notices

This project vendors portions of [Surveyor](https://github.com/Sisby-folk/surveyor) (LGPL-3.0-or-later). See [`NOTICE.md`](NOTICE.md) for attribution and licensing details.
