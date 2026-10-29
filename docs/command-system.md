# Annotation-Based Command System

Yggdrasil's core plugin provides a reflection-based command system for declaring a command tree in a handler class. Commands are registered at runtime through the server command map, with access isolated behind the version-specific NMS mapper.

## Registering a handler

A class is a command handler when it has `@Command`. Register an instance during the owning plugin's `onEnable` method:

```java
Yggdrasil.getInstance().registerCommands(this, new YggdrasilCommandDemo());
```

The first argument identifies the owning plugin. Its command registration and generated permissions are removed when that plugin disables. For handlers owned by Yggdrasil itself, use `Yggdrasil.getInstance().registerCommands(handler)`.

The call returns a `CommandRegistration`, which can be closed to unregister the commands explicitly. Registration must happen on the server's main thread, and the owner plugin must be enabled. The owner should declare Yggdrasil as a plugin dependency so its command manager is available during enable.

## Declaring commands and subcommands

`@Command` is placed on the handler class:

- `value`: command label (required).
- `aliases`: optional command aliases.
- `description`: command description.
- `permission`: optional permission shared by the handler's routes.
- `permissionDescription`: description used when Yggdrasil creates that permission.
- `permissionDefault`: Bukkit `PermissionDefault` used for that permission; defaults to `OP`.

Each executable method is annotated with `@Subcommand`. Its `value` is a whitespace-separated route relative to the root command. An empty route handles the root command itself. For example, a handler can define an empty route, `"show"`, and `"admin reload"`; users invoke those as `/profile`, `/profile show`, and `/profile admin reload`.

A command method may accept `CommandSender`, `String[]`, or both, in either parameter order. The string array contains the arguments remaining after the matched route. Methods must be instance methods and return `void`, `boolean`, or `Boolean`. Returning `false` is passed back to Bukkit as an unsuccessful execution; other valid returns count as success.

`@Subcommand` also accepts `permission`, `permissionDescription`, and `permissionDefault`. A non-empty subcommand permission overrides the class permission. When the class permission is set and a subcommand inherits it, the class's default value is inherited; otherwise the subcommand's default applies. A subcommand permission description overrides the class description when non-empty. If neither description is provided, Yggdrasil uses `Yggdrasil command permission`.

The `description` attribute on `@Subcommand` is currently metadata only; it is not shown in help or command suggestions.

## Complete example

This example registers `/ygg` (alias `/yg`) with a root `info` handler, a `greet` subcommand, and a nested `mode set` subcommand. It also provides player-name and mode tab completions.

```java
package example.plugin;

import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionDefault;

import java.util.List;

@Command(
		value = "ygg",
		aliases = {"yg"},
		description = "Demonstrates Yggdrasil commands",
		permission = "yggdrasil.demo",
		permissionDescription = "Access the Yggdrasil command demo",
		permissionDefault = PermissionDefault.OP
)
public final class YggdrasilCommandDemo {
	@Subcommand("")
	public void info(CommandSender sender) {
		sender.sendMessage("Try /ygg greet <player> or /ygg mode set <mode>.");
	}

	@Subcommand(
			value = "greet",
			permission = "yggdrasil.demo.greet",
			permissionDescription = "Greet an online player",
			permissionDefault = PermissionDefault.TRUE
	)
	public void greet(CommandSender sender, String[] args) {
		if (args.length == 0) {
			sender.sendMessage("Usage: /ygg greet <player>");
			return;
		}

		sender.sendMessage("Hello, " + args[0] + "!");
	}

	@Subcommand(
			value = "mode set",
			permission = "yggdrasil.demo.mode",
			permissionDescription = "Set the demo mode",
			permissionDefault = PermissionDefault.OP
	)
	public void setMode(CommandSender sender, String[] args) {
		if (args.length == 0) {
			sender.sendMessage("Usage: /ygg mode set <mode>");
			return;
		}

		sender.sendMessage("Demo mode set to " + args[0] + ".");
	}

	@TabComplete(value = "greet", argument = 0)
	public List<String> completePlayerName(CommandSender sender, String[] args) {
		return Bukkit.getOnlinePlayers().stream()
				.map(Player::getName)
				.toList();
	}

	@TabComplete(value = "mode set", argument = 0)
	public List<String> completeMode(CommandSender sender, String[] args) {
		return List.of("survival", "creative", "adventure", "spectator");
	}
}
```

Register it from the owning plugin's `onEnable` method:

```java
Yggdrasil.getInstance().registerCommands(this, new YggdrasilCommandDemo());
```

The root `info` route inherits `yggdrasil.demo`. The `greet` and `mode set` routes override that permission and declare their own descriptions and defaults. Each completion method receives arguments relative to its route; Yggdrasil filters the returned suggestions against the text currently being typed.

## Tab completion

Tab-completion methods are separate from command methods and use `@TabComplete`:

- `value`: route relative to the command root; empty means the root route.
- `argument`: zero-based argument position on that route. `-1` (the default) matches any argument position.

A completion method accepts the same supported parameters as a command method and must return a `List` of suggestions. The supplied `String[]` contains arguments after the matched route, including the argument currently being completed. Suggestions are filtered against the current partial text, deduplicated, and sorted without regard to case. Methods may have multiple repeatable `@TabComplete` annotations, and multiple completion methods may target the same route.

Route matching is case-insensitive, and the longest matching route is selected for execution. Tab completion suggests matching subcommand route tokens as well as results from registered completion methods. Completion results are only offered when the sender has permission for the associated route.

## Permissions

When no explicit permission is configured, Yggdrasil generates nodes using this pattern:

`<owner-plugin-name-lowercase>.command.<root>[.<subcommand.path>]`

Spaces in a subcommand route become dots. The class-level permission, when set, is used for every route that does not specify its own permission. Permissions are registered with Bukkit's plugin manager so permission-management plugins can discover their descriptions and default values. If a node already exists, Yggdrasil leaves that existing permission unchanged.

## Built-in Yggdrasil export command

The core plugin provides `/yggdrasil world export <world> [overwrite]` (permission `yggdrasil.commands.yggdrasil.export`, default `OP`). It saves and exports a loaded world's dimension data, or uses the known storage path for an unloaded world managed by `MultiverseManager`. The ZIP is written to the server's world-container directory as `<WORLD_NAME>.zip`. If that file already exists, export refuses to replace it unless the optional `overwrite` argument is supplied. Export is refused if the uncompressed world data exceeds 1 GiB, contains symbolic links, or exceeds 100,000 filesystem entries. ZIP creation runs asynchronously after the server-thread world save and preflight size scan.

## Registration and lifecycle details

The handler is inspected when registered. Annotated methods must be declared directly on the handler class; inherited methods are not currently scanned. Invalid routes, duplicate routes, unsupported method signatures, or conflicting metadata for the same permission node cause registration to fail with an `IllegalArgumentException`.

Yggdrasil uses the NMS mapper to register and unregister commands because the command-map API is subject to change between server versions. If a label or alias is already occupied, Bukkit may register the command under a fallback-prefixed name and Yggdrasil logs a warning. Registrations are cleaned up when their owner plugin disables, when the returned `CommandRegistration` is closed, or when Yggdrasil shuts down.

## Current limitations

- Arguments are delivered as `String[]`; typed parsing, required/optional argument declarations, and argument validation are not implemented.
- There is no built-in help output or automatic command usage generation.
- Handler methods are scanned only on the concrete handler class.
- The current implementation supports the NMS mapper version included in this repository; additional supported server versions need a corresponding mapper implementation.

