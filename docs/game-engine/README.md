# Game engine

The GameEngine plugin provides a game lifecycle and reusable game behaviors for Paper plugins. The core types live under `net.novauniverse.yggdrasil.gameengine`; they are distinct from Yggdrasil's general-purpose `YggdrasilModule` system.

## Concepts

- A [`Game`](games-and-components.md#games) represents one game instance and owns its players and components.
- [`GameComponent`](games-and-components.md#game-components) adds reusable behavior to a game, such as last-player-standing checks or map loading.
- [`MapModule`](map-modules/README.md) adds behavior configured per selected map, using JSON under a map's `modules` object.
- [`GameManager`](games-and-components.md#loading-and-starting-a-game) selects and starts the currently loaded game.

Game component lifecycle hooks, event registration, player callbacks, and map loading are described in [Games and components](games-and-components.md).

## Map definitions and built-in map modules

A map definition provides its identity, a world template path, and optional map-module configuration. See the [map-module guide](map-modules/README.md) for the complete map JSON structure, lifecycle details, and schemas for every built-in map module.

Each page in the [built-in map-module guide](map-modules/built-in/README.md) includes a complete map-definition example for that module, and the index page includes a combined configuration. Replace the example `template` paths with paths to your own exported world templates before use.



