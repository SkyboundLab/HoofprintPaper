# HoofprintPaper and HoofprintSquaremap

The server side of [Hoofprint](https://github.com/HestiMae/hoofprint) for Paper 26.3. Players with the Surveyor and Hoofprint client mods see the server's markers in game. The Squaremap addon shows the same markers on the web map and needs Squaremap 1.4.3.

## Commands

`/hmarker`, or `/hm`:

| Command | Who | What it does |
|---|---|---|
| `add <name> [style]` | admin | Add a marker at your position |
| `addat <name> <x> <y> <z> [world] [style]` | admin | Add a marker at coordinates |
| `remove <id>` | admin | Remove a marker by full id (`hoofprintpaper:spawn`) or bare path (`spawn`) |
| `list [world]` | everyone | List markers, optionally in one world |
| `reload` | admin | Re-read `config.yml` and `markers.yml` |
| `debug` | admin | Show the marker count, connected clients and config |

`style` is a color (`red`, `#FF0000`, a decimal value) or an item id such as `minecraft:compass`, which draws an item icon. Quote names with spaces: `/hmarker addat "Nether Hub" 50 70 30 the_nether`. `world` takes a dimension id, a bare name or a Bukkit world name.

Markers live in `plugins/HoofprintPaper/markers.yml` and go to clients on join and on every change. Player waypoints are shared only when `share-player-waypoints` is on, and only the owner or an admin can edit them. `plugins/HoofprintPaper/config.yml` sets the sharing rules, `position-ticks` and packet logging.

`hoofprintpaper.marker.admin` covers every command except `list`. Ops have it by default.
