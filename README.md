# HoofprintPaper + HoofprintSquaremap

Server side of [Hoofprint](https://github.com/HestiMae/hoofprint) for Paper 26.3. Players running the Surveyor + Hoofprint client mods see the server's markers in game; the Squaremap addon shows the same markers on the web map.

## Install

1. Drop `HoofprintPaper-1.0.0.jar` in `plugins/`.
2. Optional: drop `HoofprintSquaremap-1.0.0.jar` too. It needs [Squaremap 1.4.3](https://github.com/jpenilla/squaremap).
3. Restart the server.

Markers are stored in `plugins/HoofprintPaper/markers.yml` and served to clients on join and whenever they change.

## Commands

`/hmarker` (alias `/hm`):

| Command | Who | What it does |
|---|---|---|
| `/hmarker add <name> [style]` | admin | Marker at your position |
| `/hmarker addat <name> <x> <y> <z> [world] [style]` | admin / console | Marker at coordinates |
| `/hmarker remove <id>` | admin | Remove by full id (`hoofprintpaper:spawn`) or bare path (`spawn`) |
| `/hmarker list [world]` | `hoofprintpaper.marker.view` | List markers, optionally per world |
| `/hmarker reload` | admin | Reload markers.yml from disk |
| `/hmarker debug` | admin | Marker count, connected Surveyor clients, config |

`style` is a color (`red`, `#FF0000`, decimal) or an item id (`minecraft:compass`), which renders as an item icon. Quote names with spaces: `/hmarker addat "Nether Hub" 50 70 30 the_nether`. `world` takes a dimension id (`minecraft:the_nether`), bare name (`the_nether`), or Bukkit world name (`world_the_nether`).

Permissions: `hoofprintpaper.marker.admin`, `hoofprintpaper.marker.view` (ops bypass).

## Config

`plugins/HoofprintPaper/config.yml`:

```yaml
position-ticks: 20            # how often player positions are re-broadcast
share-player-waypoints: true  # share player-owned waypoints with other players
share-player-positions: true  # show live player positions in Hoofprint
debug-packets: false          # log Surveyor packets
```

Player waypoints are landmarks owned by a player; they are shared with others only when `share-player-waypoints` is on, and only the owner (or an admin) can edit them. The Squaremap layer follows the same rules.

## Build

Requires JDK 25 and the included Gradle wrapper:

```sh
./gradlew :bridge:test :bridge:jar :squaremap-addon:jar
```

Output in `bridge/build/libs/` and `squaremap-addon/build/libs/`. The build needs only `paper-api` and `squaremap-api` from Maven Central; the Surveyor wire protocol is plain Java in `bridge/src/main/java/garden/hestia/hoofprintpaper/wire/`, no NMS. See [NOTICE.md](NOTICE.md).
