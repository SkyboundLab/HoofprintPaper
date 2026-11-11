# HoofprintPaper + HoofprintSquaremap

Paper-side support for [Hoofprint](https://github.com/HestiMae/hoofprint) and [Squaremap](https://github.com/jpenilla/squaremap) on Paper **26.3**.

Hoofprint is a client-side Fabric mod that renders markers from [Surveyor](https://github.com/Sisby-folk/surveyor) landmarks. This project provides server-side support by implementing Surveyor's landmark protocol (`surveyor:*` plugin channels), allowing players running Surveyor + Hoofprint to view and share server markers in-game. The included Squaremap addon exposes the same markers as a web map layer.

## Components

- **HoofprintPaper** (bridge): Implements the Surveyor landmark protocol, manages marker storage/sync, and shares player positions/waypoints with compatible clients.
- **HoofprintSquaremap** (addon): Adds a per-world "Hoofprint Markers" layer to Squaremap, kept in sync with the bridge marker store.

## Requirements

- Paper **26.3** (built against `26.3.build.248`)
- [Squaremap 1.4.3](https://github.com/jpenilla/squaremap) (required only for `HoofprintSquaremap`)

## Installation

1. Place `HoofprintPaper-1.0.0.jar` in `plugins/`.
2. (Optional) Place `HoofprintSquaremap-1.0.0.jar` in `plugins/` alongside Squaremap 1.4.3.
3. Restart the server.

The bridge stores markers in `plugins/HoofprintPaper/markers.yml` and serves them to Surveyor clients on join and whenever markers change.

## Commands

Primary command: `/hmarker` (alias: `/hm`)

| Command | Access | Description |
|---|---|---|
| `/hmarker add <name> [style]` | Player, `hoofprintpaper.marker.admin` | Create a marker at your current location. |
| `/hmarker addat <name> <x> <y> <z> [world] [style]` | `hoofprintpaper.marker.admin` / console | Create a marker at specific coordinates. |
| `/hmarker remove <id>` | `hoofprintpaper.marker.admin` | Remove a marker by full id (`hoofprintpaper:spawn`) or bare path (`spawn`). |
| `/hmarker list [world]` | `hoofprintpaper.marker.view` | List markers, optionally filtered by world. |
| `/hmarker reload` | `hoofprintpaper.marker.admin` | Reload `markers.yml` from disk. |
| `/hmarker debug` | `hoofprintpaper.marker.admin` | Show bridge state (marker count, connected Surveyor clients, config). |

**Notes**
- `style` can be a color (`red`, `#FF0000`, decimal) or an item id (`compass`, `minecraft:compass`). Item styles render as item icons in Hoofprint.
- Quote names containing spaces: `/hmarker addat "Nether Hub" 50 70 30 the_nether`.
- `world` accepts a dimension id (`minecraft:the_nether`), bare name (`the_nether`), or Bukkit world name (`world_the_nether`).
- Permissions: `hoofprintpaper.marker.admin`, `hoofprintpaper.marker.view` (ops bypass).

## Configuration

`plugins/HoofprintPaper/config.yml`:

```yaml
position-ticks: 20            # how often player positions are re-broadcast
share-player-waypoints: true  # share player-owned waypoints with other players
share-player-positions: true  # show live player positions in Hoofprint
debug-packets: false          # log Surveyor packets for debugging
```

Player waypoints are landmarks owned by a player (typically created by a Surveyor client). They are shared with others only when `share-player-waypoints` is enabled, and only the owner (or an admin) can edit them. The Squaremap layer follows the same visibility rules.

## How it works

- **Bridge (`HoofprintPaper`)**: Registers the `surveyor:*` plugin channels, tracks Surveyor-capable clients, broadcasts player group/position updates, and synchronizes landmarks by diffing client-known markers against server state (sending missing markers, removing stale ones, requesting unknown client markers). Landmark payloads are encoded using the hand-written wire/NBT layer in `garden.hestia.hoofprintpaper.wire` (see [`NOTICE.md`](NOTICE.md)).
- **Addon (`HoofprintSquaremap`)**: Creates a "Hoofprint Markers" layer per Squaremap-enabled world and keeps it updated from the bridge marker store via the ServicesManager API. Markers are rendered as colored circles with a name tooltip and a click popup showing name and coordinates.
- **Scope**: Landmarks and player positions only. Terrain and structure sync are out of scope.

## Compatibility status

### Verified (2026-11-10, Paper 26.3 build 248 + Squaremap 1.4.3)

- Both plugins enable cleanly with no errors.
- Codec round-trip tests pass (5/5): colored markers, item-icon markers, lore/multi-landmark payloads, known-landmarks packets, and group packets.
- `/hmarker` commands (`add`, `addat`, `list`, `remove`, `debug`, `reload`) work as expected, including quoted names, bare world names, and bare-path removal. Markers persist in `markers.yml` across restarts.
- Squaremap layer updates are reflected live over HTTP (`tiles/<world>/markers.json`) within seconds of marker changes. (Squaremap serves marker data from memory; `markers.json` on disk is flushed on shutdown.)

### Not yet verified

- **End-to-end client interoperability:** There is currently no 26.3 release of Surveyor or Hoofprint (latest available: 1.2.4+26.1 / 1.3.0+26.1), so live testing with a compatible Fabric client has not been performed. In particular, in-game marker visibility/editing and client waypoint sharing still require validation with a real Surveyor + Hoofprint client on 26.3.

## Building from source

Requires JDK 25 and the included Gradle wrapper.

The Surveyor wire protocol is implemented in plain Java (`bridge/src/main/java/garden/hestia/hoofprintpaper/wire/`), so the build depends only on `paper-api` and `squaremap-api` from Maven Central (no NMS, paperweight, vendored jars, or secrets).

```sh
./gradlew :bridge:test :bridge:jar :squaremap-addon:jar
```

Build outputs:
- `bridge/build/libs/`
- `squaremap-addon/build/libs/`

GitHub Actions runs the same build via `.github/workflows/build-dev.yml` and publishes artifacts to the `latest` release on pushes to `main`.

### Wire format verification

Protocol compatibility is enforced by tests:
- `GoldenCompatibilityTest` decodes byte captures produced by the previous NMS/DFU-based encoder and validates decoded values.
- `LandmarkCodecTest` round-trips packet/component types through the current codecs.

**Note:** NBT compound entry order is now insertion order (instead of DFU's internal hash order). This does not affect protocol compatibility because clients decode compounds as maps.
