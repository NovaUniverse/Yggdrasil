# Logger System

Yggdrasil provides a central, Adventure-component-based logger for plugin and framework code. It routes messages to the server console and online players according to each recipient's configured log level. Server-state work is dispatched to the main thread when logging is called asynchronously.

## Creating a logger

Create a logger after Yggdrasil has enabled. A logger name is optional; when supplied, it is the default system label shown on its messages.

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.logging.LogLevel;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;

YggdrasilLogger logger = Yggdrasil.getInstance().createLogger("Economy");
logger.info("Economy module enabled");
logger.warning("Could not load a cached balance");
logger.error("Balance update failed");
```

Calling `createLogger()` without a name omits the system label unless one is supplied for an individual message. Every named logging method has a one-argument form that uses the logger's default system and a two-argument form that overrides it for that message:

```java
logger.info("Database", "Connected");
logger.trace("Database", "Query completed in 4 ms");
```

The supported methods are `trace`, `debug`, `info`, `warning`, `error`, and `critical`. For programmatic level selection, use `log(LogLevel, message)` or `log(LogLevel, system, message)`:

```java
logger.log(LogLevel.WARNING, "Cache", "Cache miss");
```

`LogLevel.NONE` suppresses the message. The other levels are ordered by verbosity: `CRITICAL`, `ERROR`, `WARNING`, `INFO`, `DEBUG`, `TRACE`. A threshold includes its level and all more severe levels. For example, an `INFO` threshold shows `INFO`, `WARNING`, `ERROR`, and `CRITICAL`; `TRACE` shows every level.

## Output and colors

Each formatted message includes its system label, when present, its level, and the message. The system label is blue. Levels use these colors in both chat and console:

| Level | Color |
| --- | --- |
| `CRITICAL` | Dark red |
| `ERROR` | Red |
| `WARNING` | Yellow |
| `INFO` | Blue |
| `DEBUG` | Light blue |
| `TRACE` | Purple |

The console has its own threshold, while each player receives messages according to their own threshold. The default threshold for both is `INFO`.

## Runtime level command

Players and the console can change their threshold with:

```text
/yggdrasil logger set <LEVEL>
```

Use any `LogLevel` name, including `NONE`. A player's selection lasts for that online session and is removed when they log out. Setting a player's level to `NONE` disables their log output for the rest of that session. The console's selection is saved immediately to `plugins/Yggdrasil/logger.yml` and restored at startup. Yggdrasil creates this file with `level: INFO` when it does not exist.

The command requires `yggdrasil.command.yggdrasil.logger.level` (default: operators).

## Default player thresholds from permissions

Yggdrasil dynamically registers one default-level permission for each level except `NONE`:

```text
yggdrasil.logger.default.critical
yggdrasil.logger.default.error
yggdrasil.logger.default.warning
yggdrasil.logger.default.info
yggdrasil.logger.default.debug
yggdrasil.logger.default.trace
```

They default to false. A level is enabled only when the permission is explicitly granted to the player (for example, through LuckPerms); operator status alone does not grant it. If a player has one or more of these permissions, the most verbose granted level is used as that player's default threshold. For example, `yggdrasil.logger.default.warning` enables warnings and more severe messages; if the player also has `yggdrasil.logger.default.trace`, the effective threshold is `TRACE` and all messages are shown. If no level permission is granted, the default is `INFO`. A runtime level selected with the command overrides this permission-based default until logout.

## Registering permissions dynamically

Yggdrasil also exposes permission registration helpers on the plugin instance:

- `registerPermission(permission)` registers with `PermissionDefault.OP` and a generic description.
- `registerPermission(permission, defaultValue)` uses the supplied `PermissionDefault` and a generic description.
- `registerPermission(permission, defaultValue, description)` specifies both.

For example:

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

Permission permission = Yggdrasil.getInstance().registerPermission(
        "myplugin.feature.use",
        PermissionDefault.FALSE,
        "Allows use of the feature"
);
```

Registration must happen on the server's main thread. If the permission node already exists, Yggdrasil returns the existing permission without changing it. Permission nodes created by Yggdrasil are removed when Yggdrasil disables.

