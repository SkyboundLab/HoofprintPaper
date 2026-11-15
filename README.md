# HoofprintPaper and HoofprintSquaremap

The server side of [Hoofprint](https://github.com/HestiMae/hoofprint) for Paper 26.3. Players running the Surveyor and Hoofprint client mods see the server's markers in game. The Squaremap addon shows the same markers on the web map.

## Install

1. Put `HoofprintPaper-1.0.0.jar` in `plugins/`.
2. Optional: put `HoofprintSquaremap-1.0.0.jar` in `plugins/` too. It needs [Squaremap 1.4.3](https://github.com/jpenilla/squaremap).
3. Restart the server.

Markers are stored in `plugins/HoofprintPaper/markers.yml`. The server sends them to clients when they join and again whenever a marker changes.

## Commands

`/hmarker`, or `/hm`:

| Command | Who | What it does |
|---|---|---|
| `/hmarker add <name> [style]` | admin | Add a marker at your position |
| `/hmarker addat <name> <x> <y> <z> [world] [style]` | admin or console | Add a marker at the given coordinates |
| `/hmarker remove <id>` | admin | Remove a marker by full id (`hoofprintpaper:spawn`) or bare path (`spawn`) |
| `/hmarker list [world]` | everyone | List markers, optionally in one world |
| `/hmarker reload` | admin | Reload `config.yml` and `markers.yml` from disk |
| `/hmarker debug` | admin | Show the marker count, connected Surveyor clients and the config |

`style` is a color (`red`, `#FF0000`, a decimal value) or an item id such as `minecraft:compass`, which draws an item icon. Quote names that contain spaces: `/hmarker addat "Nether Hub" 50 70 30 the_nether`. `world` takes a dimension id (`minecraft:the_nether`), a bare name (`the_nether`) or a Bukkit world name (`world_the_nether`).

## Permissions

`hoofprintpaper.marker.admin` allows every `/hmarker` command except `list`, which anyone can run. Ops have the permission by default.

## Config

`plugins/HoofprintPaper/config.yml`:

```yaml
position-ticks: 20            # how often player positions are re-broadcast
share-player-waypoints: true  # share player-owned waypoints with other players
share-player-positions: true  # show live player positions in Hoofprint
debug-packets: false          # log Surveyor packets
```

Player waypoints are landmarks owned by a player. The server shares them with other players only when `share-player-waypoints` is on, and only the owner or an admin can edit them. The Squaremap layer follows the same rules.

## Build

The build needs JDK 25 and the included Gradle wrapper:

```sh
./gradlew :bridge:test :bridge:jar :squaremap-addon:jar
```

The jars land in `bridge/build/libs/` and `squaremap-addon/build/libs/`.

The build needs only `paper-api` and `squaremap-api` from Maven Central. The Surveyor wire protocol is plain Java in `bridge/src/main/java/garden/hestia/hoofprintpaper/wire/` and uses no NMS. See [NOTICE.md](NOTICE.md).
