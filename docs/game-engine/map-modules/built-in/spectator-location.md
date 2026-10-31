# Spectator location — `yggdrasil.spectator_location`

This module stores a world-independent spectator position. It does not teleport players itself; a game implementation should read the location and move eliminated or spectator players as appropriate.

## Configuration

| Field | Required | Type | Description |
| --- | --- | --- | --- |
| `location` | Yes | object | Location with numeric `x`, `y`, `z`; optional `yaw` and `pitch` default to `0`. |

## Complete map-definition example

Replace the template path with a real world template relative to the map-template directory passed to `MapRepository.readMaps`.

```json
{
  "name": "spectator_platform",
  "display_name": "Spectator Platform",
  "description": "A small arena with a dedicated spectator platform.",
  "template": "templates/spectator_platform.zip",
  "modules": {
    "yggdrasil.spectator_location": {
      "location": {
        "x": 0.5,
        "y": 90,
        "z": 0.5,
        "yaw": 180,
        "pitch": 0
      }
    }
  }
}
```

