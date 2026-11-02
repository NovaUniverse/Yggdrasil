# Games and game components

## Games

A `Game` is a plugin-owned instance managed by `GameManager`. Extend `Game` to implement a game and attach its reusable components in the constructor. The two-argument constructor uses the class's simple name as the display name; the three-argument constructor accepts a nonblank custom name.

```java
public final class ExampleGame extends Game {
    public ExampleGame(Plugin plugin) {
        super(plugin, false, "Example Arena");
        addGameComponent(GameMap.class);
        addGameComponent(LastManStanding.class);
    }

    @Override
    protected void onStart() {
        // Initialize game-specific state.
    }
}
```

A component class must have a constructor that accepts the owning game type expected by the component loader (`Game` for standard components). Components can only be attached before `load()` is called; an assignable component type can only be attached once.

### Lifecycle order

1. `Game.load()` calls each component's `onLoad()`, enables modules required by the components, then calls the game's `onLoad()`.
2. `Game.start()` obtains any populated players, registers listener components, calls each component's `preStart()`, registers the game's listener, calls component `onStart()` hooks, and then the game's `onStart()` hook. It marks the game running and fires `GameStartedEvent` after those hooks succeed.
3. `Game.end(reason)` unregisters game/component listeners, calls component `onEnd(reason)` hooks, calls the game's `onEnd(reason)`, updates the ended/running state, and fires `GameEndedEvent`.

Bukkit/Paper world and player operations must run on the server thread. Game event listeners are unregistered synchronously during `end()`; an event dispatch already in progress may still finish its current handler snapshot.

### Players and events

Games store participating player UUIDs. Use `addPlayer` and `removePlayer` to update membership; these operations invoke the game's protected hooks, fire `GamePlayerAddedEvent` or `GamePlayerRemovedEvent`, and notify components. `removePlayer` accepts an optional killer UUID, which is propagated to the removal hook and event. `GamePlayerRemovedEvent.getPlacement()` is the number of players remaining after removal plus one. In team games, removing the last remaining game participant from a team also fires `GameTeamRemovedEvent` after the player event; its placement is the number of other teams still represented by game participants plus one. Adding/removing players directly from the mutable list returned by `getPlayers()` bypasses those notifications and should be avoided.

A `GamePopulator`, if configured on `GameManager`, returns players to add when the game starts. Games can also prepare players with `preparePlayer(Player)` and record a winner while running.

## Game components

`GameComponent` is reusable behavior attached to a `Game`. Implement lifecycle hooks for setup and cleanup, or player hooks for membership changes. Components can declare required Yggdrasil modules during construction; those modules are required when the game loads. A component implementing Bukkit `Listener` is registered for the game's lifetime and unregistered when it ends.

Implemented components:

| Component | Purpose |
| --- | --- |
| `GameMap` | Picks a `GameMapData`, loads its temporary world, constructs configured map modules, and forwards lifecycle/player callbacks. |
| `LastManStanding` | Checks remaining solo players or teams and sets the winner/ends the game when one remains. |
| `EliminatePlayerOnDeath` | Removes participating players after death and passes the killer UUID, when available. |

## Loading and starting a game

`GameManager` owns the current game, the map repository/picker, and the optional player populator. Call `loadGame(game)` to assign and load a game. `startGame()` returns whether the loaded game successfully reached its started state. The `/game start` command starts the lobby countdown if the GameLobby module is enabled; otherwise it starts the game directly. See [built-in commands](../built-in-commands.md#gameengine).

When GameLobby is enabled, it fires `GameLobbyCountdownStartedEvent` after a countdown successfully starts; `getCountdownMilliseconds()` reports its configured duration. An interrupted countdown fires `GameLobbyCountdownStoppedEvent`, while a completed countdown fires `GameLobbyCountdownFinishedEvent` immediately before GameLobby triggers the game start. A countdown that cannot start does not fire the started event, and stopping an inactive countdown does not fire the stopped event.

`GameMap` requires `MultiverseManager`. Before starting, it asks the configured `MapPicker` for a map, verifies its template, creates a temporary managed world, and instantiates each map module configured on that map. The game-map world is available from `GameMap.getWorld()` after the map has loaded.

For JSON map metadata and built-in map-module configuration, see [Map modules](map-modules/README.md).




