# HoofprintPaper & HoofprintSquaremap

The server-side implementation of [Hoofprint](https://github.com/HestiMae/hoofprint) for Paper 26.3.

Players using the **Surveyor** and **Hoofprint** client mods can see server markers in-game. **HoofprintSquaremap** displays the same markers on the web map and requires Squaremap 1.4.3.

## Commands

Use `/hmarker` or `/hm` to manage markers.

| Command | Permission | Description |
|---|---|---|
| `add <name> [style]` | Admin | Add a marker at your current position. |
| `addat <name> <x> <y> <z> [world] [style]` | Admin | Add a marker at specific coordinates. |
| `remove <id>` | Admin | Remove a marker by full ID or bare path. |
| `list [world]` | Everyone | List all markers, optionally filtered by world. |
| `reload` | Admin | Reload `config.yml` and `markers.yml`. |
| `debug` | Admin | Show marker counts, connected clients, and configuration. |

## Marker styles

The optional `style` argument accepts:

- **Colors:** Named colors (`red`), hex values (`#FF0000`), or decimal values.
- **Item icons:** Minecraft item IDs, such as `minecraft:compass`.

Names containing spaces must be quoted.

Example:
`/hmarker addat "Nether Hub" 50 70 30 the_nether`

The optional `world` argument accepts a dimension ID, bare world name, or Bukkit world name.

## Configuration

Markers are stored in:

`plugins/HoofprintPaper/markers.yml`

Markers are automatically sent to clients when they join and whenever markers change.

Additional settings are available in:

`plugins/HoofprintPaper/config.yml`

These include:

- `share-player-waypoints` – Controls whether player waypoints are shared.
- `position-ticks` – Configures position update intervals.
- Packet logging.

Player waypoints can only be edited by their owner or an admin.

## Permissions

- `hoofprintpaper.marker.admin` – Grants access to all commands except `list`.
- Server operators receive this permission by default.
