# Built-in modules

Yggdrasil's built-in modules are independently enabled components managed by the core plugin's `ModuleManager`.

| Module | Documentation | Summary |
| --- | --- | --- |
| Cooldown manager | [cooldown-manager.md](cooldown-manager.md) | Player cooldowns keyed by `NamespacedKey`, with tick-based and real-time durations. |
| Multiverse manager | [multiverse-manager.md](multiverse-manager.md) | Opt-in managed dimensions configured in `multiverse.yml`, with permanent/temporary retention. |
| Scoreboard manager | [scoreboard-manager.md](scoreboard-manager.md) | Packet-based sidebar scoreboards with per-player overrides that leave the native scoreboard untouched. |
| Team manager | [team-manager.md](team-manager.md) | Provides a provider-backed API for querying teams, members, and online team players. |

Only implemented built-in modules are listed here. Add a page and update this table when another built-in module is introduced.

## GameEngine map modules

GameEngine map modules are a separate system from the Yggdrasil modules listed above. They are configured per game map and loaded by the `GameMap` game component. See the [GameEngine documentation](../game-engine/README.md) and its [built-in map-module guide](../game-engine/map-modules/README.md) for all built-in map modules and complete demo configurations.
