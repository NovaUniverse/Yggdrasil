# Module system

Yggdrasil modules provide plugin-like components that can be registered, enabled, disabled, and unloaded independently while remaining owned by a Bukkit/Paper plugin. The API is in `net.novauniverse.yggdrasil.module`.

## Creating a module

Extend `YggdrasilModule` and pass a module name to `super`. The name is combined with the owning plugin's namespace when the manager registers the module. For example, a plugin named `ExamplePlugin` registering a module named `greeter` has the key `exampleplugin:greeter`.

Modules require a no-argument constructor. The manager attaches the owning plugin after construction, so constructors must not call `getPlugin()`; use it from `onLoad()` or a later lifecycle hook instead. Registration errors distinguish a missing no-argument constructor from an exception thrown inside the constructor.

Lifecycle methods are optional. `onLoad()`, `onEnable()`, and `onDisable()` default to no-ops; override only the methods the module needs. `onLoad()` runs once after registration, `onEnable()` runs when the module starts, and `onDisable()` runs when it stops.

If startup cannot continue, call `fail(reason)` from `onEnable()`. This aborts startup, runs the normal cleanup hook, and records the failure reason. Uncaught runtime exceptions from `onLoad()` or `onEnable()` are logged with their stack traces and do not propagate to the caller; the module is marked failed and `hasStartupFailed()` / `getStartupFailureReason()` expose the failure. Auto-enable also continues without throwing for hook failures. A failed module cannot be enabled again until it is unregistered and registered again. Exceptions from `onDisable()` are logged, while cleanup continues and the module is considered disabled.

```java
package com.exampleplugin.modules;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class GreeterModule extends YggdrasilModule implements Listener {
    public GreeterModule() {
        super("greeter");
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        event.getPlayer().sendMessage("Hello, " + event.getPlayer().getName() + "!");
    }
}
```

A module implementing `Listener` has its events registered when the module is enabled and unregistered when it is disabled. Bukkit/Paper event work runs on the server thread, as do module lifecycle operations.

## Registering and starting modules

A consuming plugin can register the greeter during its `onEnable()` method. Registration calls `onLoad()`; pass `true` to enable it immediately:

```java
import net.novauniverse.yggdrasil.Yggdrasil;

@Override
public void onEnable() {
    Yggdrasil.getInstance().getModuleManager()
            .registerModule(this, GreeterModule.class, true);
}
```

To register without enabling, omit the third argument or pass `false`, then start it later:

```java
var manager = Yggdrasil.getInstance().getModuleManager();
manager.registerModule(this, GreeterModule.class);
manager.enableModule(GreeterModule.class);
```

The manager also supports namespaced-key operations, for example:

```java
manager.enableModule("exampleplugin:greeter");
manager.disableModule("exampleplugin:greeter");
boolean running = manager.isEnabled("exampleplugin:greeter");
GreeterModule greeter = manager.require(GreeterModule.class);
var byKey = manager.require("exampleplugin:greeter");
boolean greeterRunning = greeter.isEnabled();
greeter.enable();
greeter.disable();
```

Registered module instances expose `isEnabled()`, `enable()`, and `disable()` convenience methods. `isEnabled()` returns `false` before registration or when the module is not fully enabled; during lifecycle transitions it returns `true` only once the module reaches the enabled state. The enable/disable methods delegate to the module manager, preserving dependency enabling and dependent cleanup behavior.

`require(GreeterModule.class)` and `require("exampleplugin:greeter")` attempt to enable the registered module and its dependencies if it is not already enabled, then return its instance. Hook failures are logged and can be checked with `hasStartupFailed()`; they are not thrown by `require`. Calling `require` for an already-enabled module is a no-op. If the module has not been registered, `require` throws `IllegalStateException`; it does not register or load the module.

`getModule(GreeterModule.class)` returns the requested module type (or `null` if it is not registered). `getModule("exampleplugin:greeter")` returns a `YggdrasilModule` (or `null`). `getModules()` returns an immutable snapshot of registered modules.

## Auto-loading

Annotate concrete modules with `@AutoLoad`. The annotation's `autoEnable` option defaults to `false`:

```java
import net.novauniverse.yggdrasil.module.AutoLoad;

@AutoLoad(autoEnable = true)
public final class GreeterModule extends YggdrasilModule implements Listener {
    // Same no-argument constructor and event handler as above.
}
```

Ask the manager to scan the plugin's package from the plugin's `onEnable()` method:

```java
@Override
public void onEnable() {
    Yggdrasil.getInstance().getModuleManager()
            .scanForModules(this, "com.exampleplugin.modules");
}
```

The scan discovers annotated module classes in that package and its subpackages, skips classes already registered with that manager, and registers discovered modules. Modules marked `autoEnable = true` are enabled after discovery and registration has completed, allowing dependencies found in the same scan to be available regardless of scan order. The scan returns the number of modules it registered.

Discovered module classes must be concrete and have a no-argument constructor.

## Dependencies and lifecycle order

Declare required module classes in the constructor with `addDependency`:

```java
public ReportsModule() {
    super("reports");
    addDependency(LoggingModule.class);
}
```

The dependency must be registered before the dependent module can start. Attempting to enable a module with an unregistered dependency throws `IllegalStateException`. Enabling a module automatically enables its registered dependencies first. Cyclic dependencies are rejected. If a dependency's startup fails, the dependent is also marked as failed and does not run its `onEnable()` hook; its failure reason identifies the dependency that failed.

When a module is disabled, enabled modules that depend on it are disabled first. Thus a dependent's `onDisable()` runs before the dependency's `onDisable()`. When the owning plugin is disabled, its modules are disabled and unregistered as part of cleanup. The Yggdrasil manager also shuts down its remaining modules when Yggdrasil itself is disabled.

Modules may also be stopped or removed explicitly:

```java
manager.disableModule(GreeterModule.class);
manager.unregisterModule(GreeterModule.class);
```

Disabling leaves the module registered so it can be enabled again. Unregistering disables it and its enabled dependents first, then removes it from the manager.

## Built-in modules

See the [built-in modules documentation](modules/README.md) for the available modules and their APIs.

The GameEngine also has a separate `MapModule` abstraction for behavior configured on individual game maps. These are not `YggdrasilModule` instances: they are constructed by `GameMap` from map-definition JSON and receive game/map lifecycle callbacks. See [Games and game components](game-engine/games-and-components.md) and the [map-module guide](game-engine/map-modules/README.md).

