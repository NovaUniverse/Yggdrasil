# Cooldown manager

`CooldownManager` is a built-in module in `net.novauniverse.yggdrasil.module.modules.cooldown`. Yggdrasil registers and enables it during core startup. Retrieve it through the module manager; it does not use a static singleton:

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.module.modules.cooldown.CooldownManager;
import net.novauniverse.yggdrasil.module.modules.cooldown.CooldownTimeMode;
import org.bukkit.NamespacedKey;
import java.time.Duration;

CooldownManager cooldowns = Yggdrasil.getInstance().getModuleManager()
        .getModule(CooldownManager.class);
NamespacedKey dashKey = new NamespacedKey(this, "dash");
```

The `NamespacedKey` identifies a cooldown and its owning plugin: Bukkit creates it with the plugin name as the namespace. Cooldowns are stored per player. Each player can have only one cooldown for a key; setting it again replaces the existing cooldown.

## Setting a cooldown

Set a tick-based cooldown for short rate limits:

```java
cooldowns.setCooldownTicks(player, dashKey, 40L);
```

Tick durations advance with server ticks, so low TPS extends their real elapsed time. Set a real-time cooldown when it should be unaffected by server tick rate:

```java
cooldowns.setCooldownMillis(player, dashKey, 2_000L);
// Or use java.time.Duration for finer-grained durations.
cooldowns.setCooldown(player, dashKey, Duration.ofSeconds(2));
```

The general method is also available for explicitly selecting the mode:

```java
cooldowns.setCooldown(player, dashKey, 40L, CooldownTimeMode.TICKS);
cooldowns.setCooldown(player, dashKey, 2_000L, CooldownTimeMode.REAL_TIME);
```

All durations must be positive. The key's namespace must resolve to a registered, enabled plugin. Cooldown operations must run on the server thread. When a plugin is disabled, cooldowns whose key uses that plugin's namespace are removed for every player.

## Checking and querying cooldowns

```java
if (cooldowns.hasCooldown(player, dashKey)) {
    long ticksLeft = cooldowns.getTimeLeftTicks(player, dashKey);
    long millisLeft = cooldowns.getTimeLeftMillis(player, dashKey);
}
```

Both time-left methods return `0` when the cooldown is absent or expired. Tick cooldowns converted to milliseconds and real-time cooldowns converted to ticks use a standard 20 ticks per second; these cross-mode values are estimates. `getCooldowns(player)` returns an immutable list of `CooldownInfo` snapshots containing the player UUID, key (including its owner namespace), time mode, and remaining time in both units.

## Removing cooldowns and cleanup

```java
cooldowns.deleteCooldown(player, dashKey);
cooldowns.clearCooldowns(player, dashKey); // All this plugin's cooldowns for this player.
cooldowns.clearCooldowns(player);      // All cooldowns for this player.
```

The namespace-specific clear method uses only `namespaceKey.getNamespace()`, so any key in the plugin's namespace can be passed. Clear methods return the number of entries removed. `deleteCooldown` returns whether the key had a stored entry. When the cooldown module is disabled, its cleanup task is cancelled and all remaining cooldowns are cleared.




