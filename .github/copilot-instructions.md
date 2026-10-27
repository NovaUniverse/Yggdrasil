# Copilot instructions for Yggdrasil

## Project purpose

Yggdrasil is a Java framework and core plugin for building Minecraft server plugins on Paper. It is intended to provide reusable plugin-development features, including an annotation-based command system, runtime-enableable modules, a minigame engine, player teams, and utility/helper APIs. Treat these as planned or evolving capabilities unless they are implemented in the current source; do not assume a feature exists just because it is part of the project vision.

## Repository layout

This is a multi-project Gradle build using Kotlin DSL:

- `yggdrasil/` — core plugin, Paper integration, and the version-selected NMS mapper loader.
- `yggdrasil-game-engine/` — game-engine plugin/module; it depends on `Yggdrasil`.
- `yggdrasil-nms-mapper/` — shared abstract API for version-specific NMS implementations.
- `yggdrasil-nms-v26_3/` — NMS implementation for the corresponding Minecraft/Paper version.

Java packages use the `net.novauniverse.yggdrasil` namespace, with subpackages by feature. Plugin descriptors live in each plugin module's `src/main/resources/plugin.yml`.

## Technical constraints and conventions

- Use Java 25 and the existing Gradle Kotlin DSL configuration. Keep source encoding UTF-8 and follow the surrounding Java formatting and naming conventions.
- Use Paper APIs, not Spigot-specific dependencies. Paper API is configured centrally through `paperApiVersion` in the root `build.gradle.kts` and is currently `26.3.build.223-stable`.
- Keep dependencies aligned with the module boundaries above. The core plugin shades the NMS mapper and version modules into its distributable; the game engine declares the core plugin as a compile-only API dependency.
- Keep version-specific server internals isolated in `yggdrasil-nms-v*` modules. Put shared contracts in `yggdrasil-nms-mapper`; add a version module following the existing package/class naming pattern when supporting another Minecraft version. Do not introduce NMS references into general-purpose APIs when a Paper API can do the job.
- Preserve plugin lifecycle correctness: initialize resources during enable, release them during disable, and make initialization failures explicit and safe. Do not retain static plugin instances or event/task registrations after shutdown.
- Minecraft server APIs are generally main-thread confined. Use Bukkit/Paper scheduling APIs for server-state work; do not perform Bukkit operations from asynchronous tasks.
- For runtime-enableable modules, design explicit lifecycle and ownership of listeners, tasks, and resources so disabling a module cleans up everything it registered. Keep module boundaries small and avoid hidden global state.
- For public APIs, prefer clear contracts, null-safe behavior, and useful validation/errors. Keep implementation details internal where possible, and update callers/tests when changing an API.
- When adding commands, teams, utilities, or game-engine features, follow existing project patterns first. Keep framework abstractions independent of a particular consuming plugin wherever practical.
- Do not commit generated build output, jars, IDE metadata, or credentials. Publishing uses repository credentials supplied by the local Gradle environment; never hard-code secrets.

## Build and validation

Run Gradle from the repository root with the wrapper:

- `./gradlew build` — compile and build all modules.
- `./gradlew :yggdrasil:build` — build the core plugin.
- `./gradlew :yggdrasil-game-engine:build` — build the game-engine module.

There are currently no established test conventions visible in the project. Add focused automated tests for new logic where practical, especially logic that can be tested without a running Minecraft server. At minimum, run the relevant Gradle build after Java or build-configuration changes. Do not invoke publishing/deploy tasks unless explicitly requested.

