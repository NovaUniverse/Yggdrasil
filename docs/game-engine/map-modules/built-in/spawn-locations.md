# Spawn locations — `yggdrasil.spawn_locations`

This module stores one or more world-independent spawn locations for a game map. Game code is responsible for assigning players or teams to those locations. The optional `color` value can associate a location with a team color.

## Configuration

| Field | Required | Type | Default | Description |
| --- | --- | --- | --- | --- |
| `locations` | Yes | array of objects | — | Spawn positions. Each object requires numeric `x`, `y`, `z`; `yaw` and `pitch` are optional and default to `0`. |
| `locations[].color` | No | string | none | Bukkit `DyeColor` name, for example `RED` or `LIGHT_BLUE`. |
| `one_per_team` | No | boolean | `false` | Marks the configuration as assigning one spawn per team; game logic decides how to use it. |
| `size` | No | integer | `1` | Width of the spawn area interior. Used by the spawn-cage module; use a positive value. |

## Complete map-definition example

Replace `templates/team_arena.zip` with a world-template path relative to the map-template directory passed to `MapRepository.readMaps`.

```json
{
  "name": "team_arena",
  "display_name": "Team Arena",
  "description": "Four team spawn points around a central arena.",
  "template": "templates/team_arena.zip",
  "modules": {
    "yggdrasil.spawn_locations": {
      "locations": [
        { "x": -12.5, "y": 64, "z": 0.5, "yaw": 90, "pitch": 0, "color": "RED" },
        { "x": 12.5, "y": 64, "z": 0.5, "yaw": -90, "pitch": 0, "color": "BLUE" },
        { "x": 0.5, "y": 64, "z": -12.5, "yaw": 0, "pitch": 0, "color": "GREEN" },
        { "x": 0.5, "y": 64, "z": 12.5, "yaw": 180, "pitch": 0, "color": "YELLOW" }
      ],
      "one_per_team": true,
      "size": 3
    }
  }
}
```

`size: 3` describes a 3×3 interior around each spawn and is used by `yggdrasil.spawn_cages` when that module is also configured.

