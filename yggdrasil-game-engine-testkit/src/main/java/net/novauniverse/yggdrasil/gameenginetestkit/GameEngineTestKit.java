package net.novauniverse.yggdrasil.gameenginetestkit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.CommandRegistration;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game.GameEndedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.player.GamePlayerAddedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.player.GamePlayerRemovedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game.GameStartedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.team.GameTeamRemovedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.populator.GamePopulator;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.GameLobby;
import net.novauniverse.yggdrasil.gameenginetestkit.devkit.DevKitCommand;
import net.novauniverse.yggdrasil.gameenginetestkit.team.TeamCommand;
import net.novauniverse.yggdrasil.gameenginetestkit.team.TestTeamProvider;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/** Plugin entry point for the GameEngineTestKit testbed. */
public final class GameEngineTestKit extends JavaPlugin implements Listener, GamePopulator {
    private static GameEngineTestKit instance;
    private YggdrasilLogger logger;
    private TeamManager teamManager;
    private TestTeamProvider testTeamProvider;
    private CommandRegistration teamCommandRegistration;
    private CommandRegistration devKitCommandRegistration;
    private final List<Player> waitingPlayers = new ArrayList<>();

    /** Creates the test-kit plugin entry point. */
    public GameEngineTestKit() {
    }

    /**
     * Returns the enabled test-kit instance, or {@code null} when it is unavailable.
     *
     * @return test-kit instance, or {@code null} when disabled
     */
    public static GameEngineTestKit getInstance() {
        return instance;
    }

    /**
     * Returns the logger configured for this test kit.
     *
     * @return test-kit logger
     */
    public YggdrasilLogger getYLogger() {
        return logger;
    }

    /**
     * Removes a joining player from the waiting list so they are not populated twice.
     *
     * @param event player-join event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerJoin(PlayerJoinEvent event) {
        waitingPlayers.remove(event.getPlayer());
    }

    /**
     * Announces a game-start event for test-kit diagnostics.
     *
     * @param event game-start event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onGameStarted(GameStartedEvent event) {
        Bukkit.getServer().broadcast(Component.text(event.getClass().getName(), NamedTextColor.AQUA));
    }

    /**
     * Announces a game-end event for test-kit diagnostics.
     *
     * @param event game-end event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onGameEnded(GameEndedEvent event) {
        Bukkit.getServer().broadcast(Component.text(event.getClass().getName(), NamedTextColor.AQUA));
    }

    /**
     * Announces that a player joined the active game.
     *
     * @param event game-player-added event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onGamePlayerAdded(GamePlayerAddedEvent event) {
        String name = event.getUuid().toString();
        Player player = Bukkit.getPlayer(event.getUuid());
        if (player != null) {
            name = player.getName();
        }
        Bukkit.getServer().broadcast(Component.text(event.getClass().getName() + ": " + name, NamedTextColor.AQUA));
    }

    /**
     * Announces that a player left the active game.
     *
     * @param event game-player-removed event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onGamePlayerRemoved(GamePlayerRemovedEvent event) {
        String name = event.getUuid().toString();
        Player player = Bukkit.getPlayer(event.getUuid());
        if (player != null) {
            name = player.getName();
        }
        Bukkit.getServer().broadcast(Component.text(event.getClass().getName() + ": " + name, NamedTextColor.AQUA)
                .append(Component.text(" (placement: " + event.getPlacement() + ")", NamedTextColor.GRAY)));
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onGameTeamRemoved(GameTeamRemovedEvent event) {
        Bukkit.getServer().broadcast(Component.text(event.getClass().getName() + ": ", NamedTextColor.AQUA)
                .append(Component.text(event.getTeam().getDisplayName(), event.getTeam().getTextColor()))
                .append(Component.text(" (placement: " + event.getPlacement() + ")", NamedTextColor.GRAY)));
    }

    /** Loads the default configuration when the test kit is enabled. */
    @Override
    public void onEnable() {
        GameEngineTestKit.instance = this;
        this.logger = Yggdrasil.getInstance().createLogger("GameEngineTestKit");
        saveDefaultConfig();
        getLogger().info("GameEngineTestKit enabled.");

        Bukkit.getServer().getPluginManager().registerEvents(this, this);

        teamCommandRegistration = Yggdrasil.getInstance().registerCommands(this, new TeamCommand());
        devKitCommandRegistration = Yggdrasil.getInstance().registerCommands(this, new DevKitCommand());
        if (getConfig().getBoolean("use-teams", false)) {
            int teamCount = getConfig().getInt("team-count", 12);
            if (teamCount < 1) {
                getLogger().severe("The configured team-count must be at least 1.");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
            try {
                teamManager = Yggdrasil.getInstance().getModuleManager().require(TeamManager.class);
                testTeamProvider = new TestTeamProvider(teamCount);
                teamManager.setTeamProvider(testTeamProvider);
            } catch (RuntimeException exception) {
                getLogger().log(Level.SEVERE, "Could not enable and configure the team manager.", exception);
                getServer().getPluginManager().disablePlugin(this);
            }
        }

        Yggdrasil.getInstance().getModuleManager().enableModule(GameManager.class);

        File gameLobbyMapsFolder = new File(getDataFolder(), "GameLobbyMaps");
        if(!gameLobbyMapsFolder.exists()) {
            gameLobbyMapsFolder.mkdir();
        }

        GameLobby gameLobby = Yggdrasil.getInstance().getModuleManager().getModule(GameLobby.class);
        assert gameLobby != null;
        try {
            gameLobby.loadLobbyMaps(gameLobbyMapsFolder, gameLobbyMapsFolder);
        } catch (Exception e) {
            this.getYLogger().critical("Failed to load lobby maps from " + gameLobbyMapsFolder.getAbsolutePath() + ": " + e.getClass().getName());
            e.printStackTrace();
            Bukkit.getServer().getPluginManager().disablePlugin(this);
            return;
        }
        gameLobby.enable();

        GameManager gameManager = Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class);
        assert gameManager != null;
        gameManager.setPopulator(this);
    }

    /** Performs plugin shutdown when the test kit is disabled. */
    @Override
    public void onDisable() {
        if (teamManager != null && teamManager.getTeamProvider() == testTeamProvider) {
            teamManager.setTeamProvider(null);
        }
        teamManager = null;
        testTeamProvider = null;
        if (teamCommandRegistration != null) {
            teamCommandRegistration.close();
            teamCommandRegistration = null;
        }
        if (devKitCommandRegistration != null) {
            devKitCommandRegistration.close();
            devKitCommandRegistration = null;
        }
        if (instance == this) {
            instance = null;
        }
        getLogger().info("GameEngineTestKit disabled.");
    }

    /** Returns and consumes the waiting-player list when the game starts. */
    @Override
    public List<Player> populate() {
        return this.waitingPlayers;
    }
}

