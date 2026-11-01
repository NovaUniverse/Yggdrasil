# Multiverse manager

`net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager` is an API for creating and interacting with multiple managed worlds. Its main purpose is programmatic world lifecycle management; `multiverse.yml` is an optional bootstrap convenience for servers that want Yggdrasil to provision configured worlds without another plugin.

Yggdrasil always registers and enables this module, so other plugins can use its Java API without enabling YAML-based world setup. On first startup, Yggdrasil copies the bundled `multiverse.yml` into its plugin data folder. Set `enable-multiverse: true` to also provision the worlds declared there when the module starts; leave it false to use the API without automatic configured worlds. Invalid YAML bootstrap configuration does not disable the module.

Relative template paths resolve from Paper's world-container directory (the server root in a standard setup), not from `plugins/Yggdrasil`. For example, `plugins/ValhallaLobby/maps/lobby.zip` resolves to that path under the server root. Absolute template paths are used as supplied.

## Java API

Create a world with the fluent builder. Choose exactly one source (`fromSeed`, `random`, `blank`, or `fromTemplate`), configure options, and call `build()`:

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.module.modules.multiverse.ManagedWorld;
import net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

Yggdrasil yggdrasil = Yggdrasil.getInstance();
MultiverseManager multiverse = yggdrasil.getModuleManager().getModule(MultiverseManager.class);
if (multiverse == null) {
    throw new IllegalStateException("MultiverseManager is not enabled");
}
Plugin ownerPlugin = Bukkit.getPluginManager().getPlugin("ArenaPlugin");
if (ownerPlugin == null) {
    throw new IllegalStateException("ArenaPlugin is not installed");
}

ManagedWorld arena = multiverse.create("arena")
        .fromSeed(42L)
        .ownedBy(ownerPlugin) // Optional; omitted means Yggdrasil owns the world.
        .withRetention(MultiverseManager.Retention.TEMPORARY)
        .withAutosave(true)
        .withPlayerUnloadAction(MultiverseManager.PlayerUnloadAction.SEND_TO_PRIMARY_WORLD)
        .build();

World bukkitWorld = arena.getWorld().orElseThrow();
// Later, when the arena is no longer needed:
arena.unload();
```

### Create a world from a template

Pass the path to a template folder or ZIP to `fromTemplate()`. The template is copied into managed world storage; the source remains unchanged. A template must contain dimension data with a `region/` directory at its root.

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.module.modules.multiverse.ManagedWorld;
import net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.nio.file.Path;

Plugin ownerPlugin = Bukkit.getPluginManager().getPlugin("ArenaPlugin");
if (ownerPlugin == null) {
    throw new IllegalStateException("ArenaPlugin is not installed");
}
MultiverseManager multiverse = Yggdrasil.getInstance().getModuleManager()
        .getModule(MultiverseManager.class);
if (multiverse == null) {
    throw new IllegalStateException("MultiverseManager is not enabled");
}

Path template = ownerPlugin.getDataFolder().toPath().resolve("templates/lobby.zip");
ManagedWorld lobby = multiverse.create("lobby")
        .fromTemplate(template)
        .ownedBy(ownerPlugin)
        .withRetention(MultiverseManager.Retention.TEMPORARY)
        .withAutosave(false)
        .withPlayerUnloadAction(MultiverseManager.PlayerUnloadAction.KICK)
        .build();

World lobbyWorld = lobby.getWorld().orElseThrow();
// When finished, unload the world. TEMPORARY storage is removed when MultiverseManager shuts down.
lobby.unload();
```

For `PERMANENT` storage, an existing managed world is loaded as-is; the template is only imported when that world's storage does not yet exist. Use `TEMPORARY` for disposable instances that should be replaced on provisioning and removed when the manager shuts down.

The builder API supports:

- `fromSeed(long)` / `fromSeed(String)` — normal generation with a numeric seed or Bukkit-style seed phrase.
- `random()` — normal generation with a random seed.
- `blank()` — a void world with an empty chunk generator.
- `fromTemplate(Path)` — copy a template folder or ZIP into managed dimension storage; no symlinks are created and the source is not modified.
- `withRetention(Retention)` — `PERMANENT` keeps the save; `TEMPORARY` removes the manager-owned dimension on module shutdown.
- `withAutosave(boolean)` — configures periodic autosave. Turning it off does not suppress explicit save-on-unload.
- `withPreset(String)` — accepts a Paper `WorldType` name, optionally prefixed by `minecraft:`. Custom datapack preset identifiers are not resolved by this API.
- `withGeneratorSettings(String)` — Paper generator-settings JSON, currently used for flat worlds.
- `withEnvironment(World.Environment)` — sets the Bukkit environment.
- `withPlayerUnloadAction(PlayerUnloadAction)` — configures the player policy for this world; when omitted, the manager's fallback is used.
- `ownedBy(Plugin)` — optionally assigns world ownership to an enabled plugin. The plugin's namespace is used for the dimension key/storage, and the world is unloaded when that plugin disables. Without this option, Yggdrasil owns the world.

`ManagedWorld` is a lifecycle-aware wrapper, not a subclass of Bukkit's `World`. `getWorld()` is empty when unloaded; `getOwner()` returns its owner plugin. Use `load()`, `unload()`, or `unload(save)` for lifecycle operations. `getPlayerUnloadAction()` reports this world's explicit override; if empty, `MultiverseManager.getDefaultPlayerUnloadAction()` is effective.

All world lifecycle operations must run on the server thread. Unload returns `false` if Paper refuses to unload or player handling cannot empty the world. The primary world cannot be unloaded through this manager.

## Configuration-driven worlds

When `enable-multiverse: true`, `multiverse.yml` worlds are loaded when the module enables. This setting controls only automatic world provisioning, not whether the module/API is registered. The top-level `default-unload-player-action` is a fallback; a world can override it with its own `unload-player-action`:

```yaml
enable-multiverse: true
default-unload-player-action: SEND_TO_PRIMARY_WORLD # or KICK
worlds:
  - name: lobby
    source: SEED # SEED, RANDOM, BLANK, TEMPLATE
    seed: 42
    preset: minecraft:normal
    retention: PERMANENT
    autosave: true
    environment: NORMAL
    unload-player-action: KICK
  - name: arena
    source: BLANK
    retention: TEMPORARY
    autosave: false
```

`seed` accepts a number, numeric string, or seed phrase (converted using Java's string hash, consistent with Bukkit-style string seeds). A template folder/ZIP is copied and must contain dimension data with a `region/` directory at its root. ZIP paths are validated against traversal and extraction limits. Symbolic links in template paths or folder contents are rejected; templates are copied, never symlinked.

## Paper storage model

Paper 26.3 identifies created worlds with namespaced keys and stores dimensions below the primary save's `dimensions/` directory. Yggdrasil-owned managed worlds use Yggdrasil's namespace; worlds assigned with `ownedBy(plugin)` use that owner's namespace. Their dimension data is separate from the primary overworld's dimension folder. They are **not independent Minecraft level saves**: the server's primary save is the storage container. Paper's public world-creation API does not expose a separate save-root option.

The manager uses Paper's namespaced-key world API and the `World`'s reported storage path rather than assuming old-style sibling world folders. If truly separate level saves are required, that needs a version-specific implementation.

Permanent worlds are saved on shutdown and retained. Temporary worlds are marked as manager-owned, unloaded, then removed on module shutdown. A configured temporary world's storage path is explicitly disposable: leftovers from a crash are removed when that temporary world is next provisioned. The manager does not scan or delete unrelated dimension folders.

### Existing storage behavior

- **Permanent:** if the dimension's storage already exists, it is loaded as-is; the manager creates it only when no storage exists. A changed seed, preset, or template does not reset existing chunks or replace the save.
- **Temporary:** when a new handle is first provisioned, any existing directory at that managed dimension path is unloaded if necessary and deleted before the world is created/imported. The new data is deleted when the module shuts down. Unloading and loading the same handle during one server session reuses that session's data rather than resetting it each time.

Temporary replacement will not proceed if the existing world cannot be unloaded safely (for example, players cannot be moved/kicked). The primary world is never eligible for replacement.







