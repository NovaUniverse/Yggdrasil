# Grace period — `yggdrasil.grace_period`

This module disables PvP for a configured period after the game begins. While active, it cancels direct player attacks and player-shot projectile damage only when both the attacker and victim are in the current game. It does not cancel environmental damage, non-player damage, or self-damage.

If `yggdrasil.spawn_cages` is present on the same map, the grace timer starts after the cage countdown; without spawn cages, it starts with the game.

## Configuration

| Field | Required | Type | Default | Description |
| --- | --- | --- | --- | --- |
| `grace_period_seconds` | Yes | positive integer | — | Length of the PvP protection period. |
| `warnings` | No | array of integers | `[]` | Warning times in seconds before the period ends. Each value must be at least `1` and strictly less than `grace_period_seconds`. |

## Complete map-definition example

Replace the template path with a real world template relative to the map-template directory passed to `MapRepository.readMaps`.

```json
{
  "name": "grace_arena",
  "display_name": "Grace Arena",
  "description": "PvP starts after a short protected opening.",
  "template": "templates/grace_arena.zip",
  "modules": {
    "yggdrasil.grace_period": {
      "grace_period_seconds": 15,
      "warnings": [10, 5, 3, 1]
    }
  }
}
```

