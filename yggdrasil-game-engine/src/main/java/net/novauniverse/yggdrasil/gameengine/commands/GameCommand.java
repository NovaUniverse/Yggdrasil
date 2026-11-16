package net.novauniverse.yggdrasil.gameengine.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.TimeTrigger;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.Trigger;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.GameLobby;
import net.novauniverse.yggdrasil.module.ModuleManager;
import net.novauniverse.yggdrasil.task.TimeMode;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;
import org.bukkit.permissions.PermissionDefault;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Administrative commands for controlling the active game. */
@Command(
		value = "game",
		description = "Control the active game",
		permission = "yggdrasil.gameengine.command.game",
		permissionDescription = "Base permission for GameEngine game commands",
		permissionDefault = PermissionDefault.OP
)
public final class GameCommand {
	private static final Component INVALID_ARGUMENTS = Component.text("This command takes no arguments.", NamedTextColor.RED);

	/** Creates the built-in game command handler. */
	public GameCommand() {
	}

	@Subcommand(
			value = "info",
			permission = "yggdrasil.gameengine.command.game.info",
			permissionDescription = "View information about the loaded game",
			permissionDefault = PermissionDefault.OP
	)
	public void info(CommandSender sender, String[] args) {
		if (args.length != 0) {
			sender.sendMessage(Component.text("Usage: /game info", NamedTextColor.YELLOW));
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}

		sender.sendMessage(Component.text("━━━ Game Information ━━━", NamedTextColor.GOLD));
		sender.sendMessage(infoLine("Class", game.getClass().getName()));
		sender.sendMessage(infoLine("Name", game.getName()));
		sender.sendMessage(infoLine("Started", Boolean.toString(game.hasStarted() || game.hasEnded())));
		sender.sendMessage(infoLine("Ended", Boolean.toString(game.hasEnded())));
		sender.sendMessage(Component.text("Players (" + game.getPlayers().size() + "):", NamedTextColor.GRAY));
		if (game.getPlayers().isEmpty()) {
			sender.sendMessage(Component.text("  None", NamedTextColor.DARK_GRAY));
			return;
		}
		for (UUID uuid : game.getPlayers()) {
			OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
			String name = player.getName();
			Component playerInfo = Component.text("  • ", NamedTextColor.DARK_GRAY);
			if (name != null) {
				playerInfo = playerInfo.append(Component.text(name, NamedTextColor.AQUA))
						.append(Component.text(" — ", NamedTextColor.DARK_GRAY));
			}
			sender.sendMessage(playerInfo.append(Component.text(uuid.toString(), NamedTextColor.GRAY)));
		}
	}

	@Subcommand(
			value = "start",
			permission = "yggdrasil.gameengine.command.game.start",
			permissionDescription = "Start the game or its lobby countdown",
			permissionDefault = PermissionDefault.OP
	)
	public void start(CommandSender sender, String[] args) {
		if (!requireNoArguments(sender, args)) {
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}
		if (game.isRunning()) {
			sender.sendMessage(Component.text("The game is already running.", NamedTextColor.RED));
			return;
		}

		ModuleManager moduleManager = Yggdrasil.getInstance().getModuleManager();
		GameLobby lobby = moduleManager.isEnabled(GameLobby.class)
				? moduleManager.getModule(GameLobby.class) : null;
		if (lobby != null) {
			if (lobby.isCountdownRunning()) {
				sender.sendMessage(Component.text("The game countdown is already running.", NamedTextColor.RED));
				return;
			}
			lobby.startCountdown();
			sender.sendMessage(Component.text("Game countdown started.", NamedTextColor.GREEN));
			return;
		}

		if (!manager.startGame()) {
			sender.sendMessage(Component.text("The game could not be started.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Game started.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "forcestart",
			permission = "yggdrasil.gameengine.command.game.forcestart",
			permissionDescription = "Immediately start the game",
			permissionDefault = PermissionDefault.OP
	)
	public void forceStart(CommandSender sender, String[] args) {
		if (!requireNoArguments(sender, args)) {
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}
		if (game.isRunning()) {
			sender.sendMessage(Component.text("The game has already started.", NamedTextColor.RED));
			return;
		}

		ModuleManager moduleManager = Yggdrasil.getInstance().getModuleManager();
		if (moduleManager.isEnabled(GameLobby.class)) {
			GameLobby lobby = moduleManager.getModule(GameLobby.class);
			if (lobby != null) {
				lobby.stopCountdown();
			}
		}
		if (!manager.startGame()) {
			sender.sendMessage(Component.text("The game could not be started.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Game started immediately.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "stop",
			permission = "yggdrasil.gameengine.command.game.stop",
			permissionDescription = "Force-end the active game",
			permissionDefault = PermissionDefault.OP
	)
	public void stop(CommandSender sender, String[] args) {
		if (!requireNoArguments(sender, args)) {
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}
		if (!game.isRunning()) {
			sender.sendMessage(Component.text("The game is not running.", NamedTextColor.RED));
			return;
		}
		if (!game.end("Force ended")) {
			sender.sendMessage(Component.text("The game could not be stopped.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Game stopped.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "eliminate",
			permission = "yggdrasil.gameengine.command.game.eliminate",
			permissionDescription = "Remove a player from the running game",
			permissionDefault = PermissionDefault.OP
	)
	public void eliminate(CommandSender sender, String[] args) {
		Game game = getRunningGame(sender);
		if (game == null) {
			return;
		}
		if (args.length != 1) {
			sender.sendMessage(Component.text("Usage: /game eliminate <player|uuid>", NamedTextColor.YELLOW));
			return;
		}

		OfflinePlayer target = resolveOfflinePlayer(sender, args[0]);
		if (target == null) {
			return;
		}
		if (!game.isPlayerInGame(target)) {
			sender.sendMessage(Component.text("That player is not in the current game.", NamedTextColor.RED));
			return;
		}
		if (!game.removePlayer(target, null)) {
			sender.sendMessage(Component.text("The player could not be removed from the game.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Removed " + playerLabel(target) + " from the game.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "respawnplayer",
			permission = "yggdrasil.gameengine.command.game.respawnplayer",
			permissionDescription = "Respawn a player in the running game",
			permissionDefault = PermissionDefault.OP
	)
	public void respawnPlayer(CommandSender sender, String[] args) {
		Game game = getRunningGame(sender);
		if (game == null) {
			return;
		}
		if (!(sender instanceof Player executor)) {
			sender.sendMessage(Component.text("This command can only be used by a player.", NamedTextColor.RED));
			return;
		}
		if (args.length != 1) {
			sender.sendMessage(Component.text("Usage: /game respawnplayer <player>", NamedTextColor.YELLOW));
			return;
		}

		Player target = Bukkit.getPlayerExact(args[0]);
		if (target == null) {
			sender.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
			return;
		}
		if (game.isPlayerInGame(target)) {
			sender.sendMessage(Component.text(target.getName() + " is already in the game.", NamedTextColor.RED));
			return;
		}

		Location executorLocation = executor.getLocation().clone();
		try {
			game.preparePlayer(target);
		} catch (RuntimeException exception) {
			sender.sendMessage(Component.text("Could not prepare " + target.getName() + " for the game.",
					NamedTextColor.RED));
			return;
		}
		if (!target.teleport(executorLocation)) {
			sender.sendMessage(Component.text("Could not teleport " + target.getName() + " to your location.",
					NamedTextColor.RED));
			return;
		}
		if (!game.addPlayer(target)) {
			sender.sendMessage(Component.text(target.getName() + " is already in the game.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Respawned " + target.getName() + " in the game.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "trigger list",
			permission = "yggdrasil.gameengine.command.game.trigger.list",
			permissionDescription = "List triggers registered to the game",
			permissionDefault = PermissionDefault.OP
	)
	public void listTriggers(CommandSender sender, String[] args) {
		if (args.length != 0) {
			sender.sendMessage(Component.text("Usage: /game trigger list", NamedTextColor.YELLOW));
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}
		sender.sendMessage(Component.text("━━━ Game Triggers ━━━", NamedTextColor.GOLD));
		if (game.getTriggers().isEmpty()) {
			sender.sendMessage(Component.text("No triggers are registered.", NamedTextColor.GRAY));
			return;
		}
		for (Trigger trigger : game.getTriggers()) {
			boolean paused = trigger instanceof TimeTrigger timeTrigger && timeTrigger.isPaused();
			boolean running = trigger.isRunning();
			String status = paused ? "paused" : running ? "running" : "stopped";
			NamedTextColor statusColor = paused ? NamedTextColor.GOLD
					: running ? NamedTextColor.GREEN : NamedTextColor.RED;
			Component details = Component.text("• ", NamedTextColor.DARK_GRAY)
					.append(Component.text(trigger.getId(), NamedTextColor.AQUA))
					.append(Component.text(" — ", NamedTextColor.DARK_GRAY))
					.append(Component.text(trigger.getClass().getSimpleName(), NamedTextColor.LIGHT_PURPLE))
					.append(Component.text(" — ", NamedTextColor.DARK_GRAY))
					.append(Component.text(status, statusColor))
					.append(Component.text(" — count: ", NamedTextColor.GRAY))
					.append(Component.text(trigger.getTriggerCount(), NamedTextColor.YELLOW));
			if (trigger instanceof TimeTrigger timeTrigger) {
				String timeLeft = timeTrigger.getTimeMode() == TimeMode.Ticks
						? timeTrigger.getTimeLeft() + " ticks"
						: String.format(Locale.ROOT, "%.1f seconds", timeTrigger.getTimeLeft() / 1000.0);
				details = details.append(Component.text(" — time left: ", NamedTextColor.GRAY))
						.append(Component.text(timeLeft, NamedTextColor.AQUA));
			}
			sender.sendMessage(details);
		}
	}

	@Subcommand(
			value = "trigger trigger",
			permission = "yggdrasil.gameengine.command.game.trigger.trigger",
			permissionDescription = "Manually fire a game trigger",
			permissionDefault = PermissionDefault.OP
	)
	public void trigger(CommandSender sender, String[] args) {
		Trigger trigger = getRequestedTrigger(sender, args, "trigger trigger");
		if (trigger == null) {
			return;
		}
		if (!trigger.trigger()) {
			sender.sendMessage(Component.text("That trigger is stopped.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Triggered '" + trigger.getId() + "'.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "trigger stop",
			permission = "yggdrasil.gameengine.command.game.trigger.stop",
			permissionDescription = "Stop a game trigger",
			permissionDefault = PermissionDefault.OP
	)
	public void stopTrigger(CommandSender sender, String[] args) {
		Trigger trigger = getRequestedTrigger(sender, args, "trigger stop");
		if (trigger == null) {
			return;
		}
		if (!trigger.stop()) {
			sender.sendMessage(Component.text("That trigger is already stopped.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Stopped trigger '" + trigger.getId() + "'.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "trigger start",
			permission = "yggdrasil.gameengine.command.game.trigger.start",
			permissionDescription = "Start a game trigger",
			permissionDefault = PermissionDefault.OP
	)
	public void startTrigger(CommandSender sender, String[] args) {
		Trigger trigger = getRequestedTrigger(sender, args, "trigger start");
		if (trigger == null) {
			return;
		}
		if (!trigger.start()) {
			sender.sendMessage(Component.text("That trigger is already running.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Started trigger '" + trigger.getId() + "'.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "trigger pause",
			permission = "yggdrasil.gameengine.command.game.trigger.pause",
			permissionDescription = "Pause a timed game trigger",
			permissionDefault = PermissionDefault.OP
	)
	public void pauseTrigger(CommandSender sender, String[] args) {
		TimeTrigger trigger = getRequestedTimeTrigger(sender, args, "trigger pause");
		if (trigger == null) {
			return;
		}
		if (!trigger.pause()) {
			sender.sendMessage(Component.text("That trigger is not running.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Paused trigger '" + trigger.getId() + "'.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "trigger resume",
			permission = "yggdrasil.gameengine.command.game.trigger.resume",
			permissionDescription = "Resume a paused timed game trigger",
			permissionDefault = PermissionDefault.OP
	)
	public void resumeTrigger(CommandSender sender, String[] args) {
		TimeTrigger trigger = getRequestedTimeTrigger(sender, args, "trigger resume");
		if (trigger == null) {
			return;
		}
		if (!trigger.resume()) {
			sender.sendMessage(Component.text("That trigger is not paused.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Resumed trigger '" + trigger.getId() + "'.", NamedTextColor.GREEN));
	}

	@Subcommand(
			value = "debug disable-component",
			permission = "yggdrasil.gameengine.command.game.debug.disable-component",
			permissionDescription = "Unload a game component for debugging",
			permissionDefault = PermissionDefault.OP
	)
	public void debugDisableComponent(CommandSender sender, String[] args) {
		if (args.length != 1) {
			sender.sendMessage(Component.text("Usage: /game debug disable-component <class>", NamedTextColor.YELLOW));
			return;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return;
		}

		GameComponent component = game.getGameComponents().stream()
				.filter(loaded -> loaded.getClass().getName().equals(args[0]))
				.findFirst()
				.orElse(null);
		if (component == null) {
			sender.sendMessage(Component.text("No loaded game component has class '" + args[0] + "'.",
					NamedTextColor.RED));
			return;
		}

		try {
			game.debugUnloadGameComponent(component);
		} catch (RuntimeException exception) {
			game.getGameEngineLogger().error("Debug unload failed for game component "
					+ component.getClass().getName() + ": " + exception.getMessage());
			exception.printStackTrace();
			sender.sendMessage(Component.text("Removed " + component.getClass().getName()
					+ ", but its cleanup hook failed. Check the console.", NamedTextColor.RED));
			return;
		}
		sender.sendMessage(Component.text("Disabled game component ", NamedTextColor.GREEN)
				.append(Component.text(component.getClass().getName(), NamedTextColor.AQUA))
				.append(Component.text(".", NamedTextColor.GREEN)));
	}

	@TabComplete(value = "trigger trigger", argument = 0)
	@TabComplete(value = "trigger start", argument = 0)
	@TabComplete(value = "trigger stop", argument = 0)
	public List<String> completeTriggers(CommandSender sender, String[] args) {
		Game game = getLoadedGameForCompletion();
		return game == null ? List.of()
				: game.getTriggers().stream().map(Trigger::getId).toList();
	}

	@TabComplete(value = "trigger pause", argument = 0)
	@TabComplete(value = "trigger resume", argument = 0)
	public List<String> completeTimeTriggers(CommandSender sender, String[] args) {
		Game game = getLoadedGameForCompletion();
		return game == null ? List.of()
				: game.getTriggers().stream()
						.filter(TimeTrigger.class::isInstance)
						.map(Trigger::getId)
						.toList();
	}

	@TabComplete(value = "debug disable-component", argument = 0)
	public List<String> completeGameComponents(CommandSender sender, String[] args) {
		Game game = getLoadedGameForCompletion();
		return game == null ? List.of()
				: game.getGameComponents().stream()
						.map(component -> component.getClass().getName())
						.toList();
	}

	private static boolean requireNoArguments(CommandSender sender, String[] args) {
		if (args.length == 0) {
			return true;
		}
		sender.sendMessage(INVALID_ARGUMENTS);
		return false;
	}

	private static GameManager getEnabledGameManager(CommandSender sender) {
		Yggdrasil yggdrasil = Yggdrasil.getInstance();
		if (yggdrasil == null) {
			sender.sendMessage(Component.text("Yggdrasil is not available.", NamedTextColor.RED));
			return null;
		}
		ModuleManager moduleManager = yggdrasil.getModuleManager();
		GameManager manager = moduleManager.getModule(GameManager.class);
		if (manager == null || !moduleManager.isEnabled(GameManager.class)) {
			sender.sendMessage(Component.text("The game manager is not loaded.", NamedTextColor.RED));
			return null;
		}
		return manager;
	}

	private static Game getLoadedGame(CommandSender sender, GameManager manager) {
		Game game = manager.getGame();
		if (game == null) {
			sender.sendMessage(Component.text("No game is loaded.", NamedTextColor.RED));
			return null;
		}
		if (!game.isLoaded()) {
			sender.sendMessage(Component.text("The loaded game has not completed loading.", NamedTextColor.RED));
			return null;
		}
		return game;
	}

	private static Game getLoadedGameForCompletion() {
		Yggdrasil yggdrasil = Yggdrasil.getInstance();
		if (yggdrasil == null) {
			return null;
		}
		ModuleManager moduleManager = yggdrasil.getModuleManager();
		GameManager manager = moduleManager.getModule(GameManager.class);
		if (manager == null || !moduleManager.isEnabled(GameManager.class)) {
			return null;
		}
		Game game = manager.getGame();
		return game != null && game.isLoaded() ? game : null;
	}

	private static Game getRunningGame(CommandSender sender) {
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return null;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return null;
		}
		if (!game.isRunning()) {
			sender.sendMessage(Component.text("The game is not running.", NamedTextColor.RED));
			return null;
		}
		return game;
	}

	private static Trigger getRequestedTrigger(CommandSender sender, String[] args, String usage) {
		if (args.length != 1) {
			sender.sendMessage(Component.text("Usage: /game " + usage + " <id>", NamedTextColor.YELLOW));
			return null;
		}
		GameManager manager = getEnabledGameManager(sender);
		if (manager == null) {
			return null;
		}
		Game game = getLoadedGame(sender, manager);
		if (game == null) {
			return null;
		}
		Trigger trigger = game.getTrigger(args[0]);
		if (trigger == null) {
			sender.sendMessage(Component.text("No trigger is registered with id '" + args[0] + "'.",
					NamedTextColor.RED));
		}
		return trigger;
	}

	private static TimeTrigger getRequestedTimeTrigger(CommandSender sender, String[] args, String usage) {
		Trigger trigger = getRequestedTrigger(sender, args, usage);
		if (trigger == null) {
			return null;
		}
		if (!(trigger instanceof TimeTrigger timeTrigger)) {
			sender.sendMessage(Component.text("That trigger does not use a timer.", NamedTextColor.RED));
			return null;
		}
		return timeTrigger;
	}

	private static OfflinePlayer resolveOfflinePlayer(CommandSender sender, String input) {
		try {
			return Bukkit.getOfflinePlayer(UUID.fromString(input));
		} catch (IllegalArgumentException ignored) {
			Player onlinePlayer = Bukkit.getPlayerExact(input);
			if (onlinePlayer != null) {
				return onlinePlayer;
			}
			OfflinePlayer cachedPlayer = Bukkit.getOfflinePlayerIfCached(input);
			if (cachedPlayer != null) {
				return cachedPlayer;
			}
			sender.sendMessage(Component.text("Could not find a player or UUID for '" + input + "'.",
					NamedTextColor.RED));
			return null;
		}
	}

	private static String playerLabel(OfflinePlayer player) {
		return player.getName() == null ? player.getUniqueId().toString() : player.getName();
	}

	private static Component infoLine(String label, String value) {
		return Component.text("  " + label + ": ", NamedTextColor.GRAY)
				.append(Component.text(value, NamedTextColor.AQUA));
	}
}
