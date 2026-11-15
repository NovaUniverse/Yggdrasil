# Yggdrasil

This section documents commands provided by Yggdrasil core. Unless stated otherwise, permissions default to operators (`OP`).

## `/yggdrasil`

### Worlds

- `/yggdrasil world teleport <world>` teleports the executing player to a loaded Bukkit world by name. Console cannot use this route. Permission: `yggdrasil.command.yggdrasil.world`.
- `/yggdrasil world export <world> [overwrite]` exports a loaded world, or a known world managed by `MultiverseManager`, as `<world>.zip` in the server world-container directory. Existing files are not replaced unless `overwrite` is supplied. Export validates the world data and runs ZIP creation asynchronously. Permission: `yggdrasil.command.yggdrasil.export`.

### Logger

- `/yggdrasil logger set <LEVEL>` sets the executing player's temporary log threshold, or changes the console threshold when run from the server console. Valid levels are `NONE`, `CRITICAL`, `ERROR`, `WARNING`, `INFO`, `DEBUG`, and `TRACE`. Permission: `yggdrasil.command.yggdrasil.logger.level`.

### Loot tables

- `/yggdrasil loottable list` lists loaded loot tables and their owning plugins. Permission: `yggdrasil.command.yggdrasil.loottable.list`.
- `/yggdrasil loottable test <id>` generates the selected table for the executing player, replaces their inventory with the generated loot, and drops/reports any items that do not fit. Player-only. Permission: `yggdrasil.command.yggdrasil.loottable.test`.

### Modules

- `/yggdrasil module list` lists registered modules and whether they are enabled.
- `/yggdrasil module enable <namespace>` enables a registered module by namespaced key.
- `/yggdrasil module disable <namespace>` disables a registered module by namespaced key.

These routes use generated OP-default permissions:

- `yggdrasil.command.yggdrasil.module.list`
- `yggdrasil.command.yggdrasil.module.enable`
- `yggdrasil.command.yggdrasil.module.disable`

# GameEngine

## `/game`

Each command requires an enabled game manager and a successfully loaded game.

- `/game info` displays the game's class, display name, started/ended state, and participating players with UUIDs and names when available.
- `/game start` calls `GameLobby.startCountdown()` when the GameLobby module is enabled and no countdown is running; otherwise it starts the game immediately. The lobby countdown broadcasts its start, updates the boss bar, and announces the final seconds with titles and note-block sounds before starting the game.
- `/game forcestart` stops an active lobby countdown, if present, then starts the game immediately.
- `/game stop` ends a running game with reason `Force ended`.
- `/game eliminate <player|uuid>` removes a participant from the running game without a killer UUID. The player name must be online or cached; a UUID can identify any participant.
- `/game respawnplayer <player>` prepares an online player, teleports them to the executing player's location, and adds them to the running game. The executor must be a player, and the target must not already be in the game.
- `/game trigger list` lists registered triggers, their state, and their trigger counts.
- `/game trigger trigger <id>` manually fires a trigger.
- `/game trigger start <id>` and `/game trigger stop <id>` start or stop a trigger.
- `/game trigger pause <id>` and `/game trigger resume <id>` pause or resume a timed trigger.

Permissions:

- `yggdrasil.gameengine.command.game.info`
- `yggdrasil.gameengine.command.game.start`
- `yggdrasil.gameengine.command.game.forcestart`
- `yggdrasil.gameengine.command.game.stop`
- `yggdrasil.gameengine.command.game.eliminate`
- `yggdrasil.gameengine.command.game.respawnplayer`
- `yggdrasil.gameengine.command.game.trigger.list`
- `yggdrasil.gameengine.command.game.trigger.trigger`
- `yggdrasil.gameengine.command.game.trigger.start`
- `yggdrasil.gameengine.command.game.trigger.stop`
- `yggdrasil.gameengine.command.game.trigger.pause`
- `yggdrasil.gameengine.command.game.trigger.resume`

Each permission defaults to `OP`.

# GameEngineTestKit

The following commands are provided by the optional GameEngineTestKit test plugin, not by Yggdrasil core.

## `/team`

- `/team join <number> [player]` joins a numbered team; the optional player must be online. If no player is specified, the sender must be a player.
- `/team leave [player]` leaves the current team; the optional player must be online. If no player is specified, the sender must be a player.
- `/team list` lists the test-kit teams and their members.

All `/team` routes use permission `yggdrasil.sdk.team`, which defaults to `OP`.

## `/devkit`

- `/devkit copylocation` copies the player's current coordinates and rotation as a `LocationData` JSON object.
- `/devkit copylocation centered` centers the x/z coordinates on the current block.
- `/devkit copylocation block` floors x/y/z to block coordinates and omits yaw and pitch.
- `/devkit game join [player]` adds an online player to the waiting list; when omitted, the sender must be a player and is added.
- `/devkit game leave [player]` removes an online player from the waiting list; when omitted, the sender must be a player and is removed.

The JSON is formatted with four-space indentation and written to the **server host's** system clipboard. This requires a usable system clipboard on the machine running the server; headless servers may not provide one.

All `/devkit` routes use permission `yggdrasil.sdk.devkit`, which defaults to `OP`.

