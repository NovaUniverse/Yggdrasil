# Spawn cages — `yggdrasil.spawn_cages`

This module surrounds each configured spawn area with temporary barrier blocks, shows a start countdown, and opens the cages when the countdown ends. It requires `yggdrasil.spawn_locations`; the spawn module's `size` determines the open interior width and cap size.

## Configuration

| Field | Required | Type | Description |
| --- | --- | --- | --- |
| `countdown_seconds` | Yes | positive integer | Time before the cages open. |

### Cage layout

For spawn `size = N`, the open interior and top cap are `N × N`. The cage walls are three blocks tall, with the corners left open. The cap is one barrier block layer above the walls. Thus size `1` has a 1×1 cap and size `3` has a 3×3 cap. When the countdown finishes, the module displays the remaining number as the title subtitle, then displays `GO!`; it restores the original block data afterward. Blocks are also restored when the game ends or the module's owning plugin disables.

## Complete map-definition example

This includes the required spawn-location module. Replace the template path with a real world template relative to the map-template directory passed to `MapRepository.readMaps`.

```json
{
  "name": "caged_arena",
  "display_name": "Caged Arena",
  "description": "A single size-three spawn area opens after five seconds.",
  "template": "templates/caged_arena.zip",
  "modules": {
    "yggdrasil.spawn_locations": {
      "locations": [
        { "x": 0.5, "y": 65, "z": 0.5, "yaw": 0, "pitch": 0 }
      ],
      "size": 3
    },
    "yggdrasil.spawn_cages": {
      "countdown_seconds": 5
    }
  }
}
```

