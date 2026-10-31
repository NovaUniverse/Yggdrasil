# Built-in map modules

Each guide documents one built-in module, its configuration, and a complete map-definition example:

- [Spawn locations](spawn-locations.md) — player/team spawn points and cage size.
- [Spectator location](spectator-location.md) — world-independent spectator coordinates.
- [Grace period](grace-period.md) — temporary protection from participant-versus-participant damage.
- [Spawn cages](spawn-cages.md) — timed barrier cages around configured spawn points.

## Combined example

This map definition configures all four built-in modules together. The `template` value is a placeholder path relative to the map-template directory; replace it with an existing template.

```json
{
  "name": "combined_arena",
  "display_name": "Combined Arena",
  "description": "Demonstrates all built-in map modules.",
  "template": "templates/combined_arena.zip",
  "modules": {
	"yggdrasil.spawn_locations": {
	  "locations": [
		{ "x": 0.5, "y": 65, "z": 0.5, "yaw": 0, "pitch": 0, "color": "RED" },
		{ "x": 20.5, "y": 65, "z": 0.5, "yaw": 180, "pitch": 0, "color": "BLUE" }
	  ],
	  "one_per_team": true,
	  "size": 3
	},
	"yggdrasil.spectator_location": {
	  "location": { "x": 10.5, "y": 80, "z": 10.5, "yaw": 0, "pitch": 0 }
	},
	"yggdrasil.grace_period": {
	  "grace_period_seconds": 10,
	  "warnings": [5, 3, 1]
	},
	"yggdrasil.spawn_cages": {
	  "countdown_seconds": 5
	}
  }
}
```

Spawn cages require spawn locations. With `size` set to `3`, each cage has a 3×3 open interior and a 3×3 barrier cap. The grace period begins after the cage countdown when cages are enabled.

