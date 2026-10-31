# Map modules

A map module is map-specific behavior loaded by the `GameMap` game component. Each map definition may contain a `modules` JSON object whose keys identify registered module types and whose values are module configuration objects. The GameEngine registers these built-ins under the `yggdrasil` namespace:

| Key | Required configuration | Purpose |
| --- | --- | --- |
| `yggdrasil.spawn_locations` | `locations` | Stores one or more player/team spawn locations; optional `one_per_team` and `size`. |
| `yggdrasil.spectator_location` | `location` | Stores a spectator location. The game implementation is responsible for teleporting spectators there. |
| `yggdrasil.grace_period` | `grace_period_seconds` | Temporarily cancels damage caused by one participating player to another; optional warning times. |
| `yggdrasil.spawn_cages` | `countdown_seconds` | Builds temporary barrier cages using the spawn locations and opens them after a countdown. Requires `yggdrasil.spawn_locations`. |

Each built-in module has its own guide with a complete map-definition example: [spawn locations](built-in/spawn-locations.md), [spectator location](built-in/spectator-location.md), [grace period](built-in/grace-period.md), and [spawn cages](built-in/spawn-cages.md). The [built-in modules index](built-in/README.md) includes a combined demo configuration.

## Map definition format

`MapRepository.readMaps(dataDirectory, mapsDirectory)` reads non-recursive `*.json` files from `dataDirectory`. The `template` path is relative to `mapsDirectory`, and must stay within that directory. A map definition has this shape:

```json
{
  "name": "demo_arena",
  "display_name": "Demo Arena",
  "description": "A sample game map.",
  "template": "demo_arena.zip",
  "modules": {
    "yggdrasil.spawn_locations": {
      "locations": [
        { "x": 0.5, "y": 65, "z": 0.5, "yaw": 0, "pitch": 0 }
      ]
    }
  }
}
```

The `name`, `display_name`, and `template` fields are required strings. `description` is optional and defaults to an empty string. `modules` is optional; when present, it must be an object whose values are objects. Unknown module keys fail map-module construction when that map is selected.

Each location uses `x`, `y`, and `z`; `yaw` and `pitch` are optional and default to zero. Coordinates are world-independent and are applied to the world loaded from the template.

## Built-in module details

### `yggdrasil.spawn_locations`

Configuration fields:

- `locations` (required): array of objects with numeric `x`, `y`, `z`; optional numeric `yaw`, `pitch`, and `color`.
- `color` (optional per location): a Bukkit `DyeColor` name, such as `RED` or `BLUE`.
- `one_per_team` (optional): boolean; defaults to `false`.
- `size` (optional): integer; defaults to `1`. This is the width of the open spawn area used by spawn cages and should be positive.

The accessor returns the configured spawn locations and optional team colors. The game decides how to assign players or teams to these locations.

### `yggdrasil.spectator_location`

Configuration fields:

- `location` (required): one location object with `x`, `y`, `z` and optional `yaw`, `pitch`.

This module only stores the value. Game code must perform any spectator teleportation.

### `yggdrasil.grace_period`

Configuration fields:

- `grace_period_seconds` (required): positive integer.
- `warnings` (optional): array of positive integer seconds, each strictly less than `grace_period_seconds`.

During the period, damage is cancelled only when an in-game player damages another in-game player. Direct attacks and player-shot projectiles are covered; environmental damage, non-player damage, and self-damage are not cancelled by this module. If spawn cages are configured, this grace period starts after the cage countdown; otherwise it starts with the game.

### `yggdrasil.spawn_cages`

Configuration fields:

- `countdown_seconds` (required): positive integer.

The module requires `yggdrasil.spawn_locations`. For spawn `size = N`, the open interior is `N × N`; the barrier walls are three blocks high, with corners left open, and the barrier cap is `N × N` above the spawn area. For example, size `1` has a single-block cap and size `3` has a `3 × 3` cap. When the countdown completes, the module shows the countdown number in the title subtitle, then a `GO!` title, and restores the original block data. It also restores cage blocks when the game ends or the owning plugin disables.

## Runnable configurations

The per-module Markdown guides include complete JSON configurations with placeholder template paths. Replace each template with an existing world template relative to your repository's map-template directory.


