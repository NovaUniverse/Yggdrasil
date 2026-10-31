package net.novauniverse.yggdrasil.gameengine.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.GameLobby;
import net.novauniverse.yggdrasil.module.ModuleManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.OfflinePlayer;
import org.bukkit.permissions.PermissionDefault;

import java.util.UUID;

/** Administrative commands for controlling the active game. */
@Command(
		value = "game",
		description = "Control the active game",
		permission = "yggdrasil.gameengine.commands.game",
		permissionDescription = "Base permission for GameEngine game commands",
		permissionDefault = PermissionDefault.OP
)
public final class GameCommand {
	private static final Component INVALID_ARGUMENTS = Component.text("This command takes no arguments.", NamedTextColor.RED);

	/** Displays details about the loaded game and its participants. */
	@Subcommand(
			value = "info",
			permission = "yggdrasil.gameengine.commands.game.info",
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

	/** Starts the active game, using the lobby countdown when the lobby module is enabled. */
	@Subcommand(
			value = "start",
			permission = "yggdrasil.gameengine.commands.game.start",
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

	/** Starts the active game immediately, cancelling a lobby countdown first when applicable. */
	@Subcommand(
			value = "forcestart",
			permission = "yggdrasil.gameengine.commands.game.forcestart",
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

	/** Ends the active game with the administrative reason "Force ended". */
	@Subcommand(
			value = "stop",
			permission = "yggdrasil.gameengine.commands.game.stop",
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

	/** Eliminates a game participant by exact online name, cached player name, or UUID. */
	@Subcommand(
			value = "eliminate",
			permission = "yggdrasil.gameengine.commands.game.eliminate",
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

	/** Prepares and teleports an online player back into the running game. */
	@Subcommand(
			value = "respawnplayer",
			permission = "yggdrasil.gameengine.commands.game.respawnplayer",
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






