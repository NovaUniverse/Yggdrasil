package net.novauniverse.yggdrasil.gameengine.modules.gameengine;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game.GameEndedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.player.GamePlayerAddedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.player.GamePlayerRemovedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.team.GameTeamRemovedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game.GameStartedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.populator.GamePopulator;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.Trigger;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner.GameWinner;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * Base type for a game managed by {@link GameManager}.
 * Games implements Listener by default and are automatically registered on start and unregister on stop.
 */
public abstract class Game implements Listener {
    private final Plugin plugin;
    private final String name;
    private boolean isRunning = false;
    private boolean hasEnded = false;
    private boolean loaded = false;
    private boolean useTeams = false;
    private @Nullable GameWinner winner = null;
    private final List<UUID> players = new ArrayList<>();
    private final List<GameComponent> gameComponents = new ArrayList<>();
    private final Map<String, Trigger> triggers = new LinkedHashMap<>();
    private Random random = new Random();

    /**
     * Creates a game associated with the given plugin.
     *
     * @param plugin plugin used to register this game's listeners and resources
     * @param useTeams whether this game uses teams
     */
    public Game(Plugin plugin, boolean useTeams) {
        this.plugin = plugin;
        this.useTeams = useTeams;
        this.name = getClass().getSimpleName();
    }

    /**
     * Creates a named game associated with the given plugin.
     *
     * @param plugin plugin used to register this game's listeners and resources
     * @param useTeams whether this game uses teams
     * @param name display name for this game
     * @throws IllegalArgumentException if {@code name} is null or blank
     */
    public Game(Plugin plugin, boolean useTeams, String name) {
        this.plugin = plugin;
        this.useTeams = useTeams;
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Game name cannot be null or blank.");
        }
        this.name = name;
    }

    /**
     * Returns the display name for this game.
     *
     * @return the configured display name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the plugin that owns this game.
     *
     * @return the owning plugin
     */
    public Plugin getPlugin() {
        return plugin;
    }

    /**
     * Loads this game and its components, invoking their load hooks.
     *
     * @throws IllegalStateException if this game has already been loaded
     */
    public void load() {
        if(loaded) {
            throw new IllegalStateException("Game is already loaded.");
        }
        for (GameComponent component : gameComponents) {
            component.onLoad();
            for (var module : component.getRequiredModules()) {
                Yggdrasil.getInstance().getModuleManager().require(module);
            }
        }
        this.onLoad();
        loaded = true;
    }

    /**
     * Returns whether this game's load lifecycle has completed successfully.
     *
     * @return {@code true} after loading has completed
     */
    public boolean isLoaded() {
        return loaded;
    }

    /**
     * Starts this game, registers its listeners, and fires {@link GameStartedEvent}.
     *
     * @throws IllegalStateException if this game has not been loaded or is already running
     */
    public void start() {
        if(!loaded) {
            throw new IllegalStateException("Game is not loaded.");
        }
        if(isRunning) {
            throw new IllegalStateException("Game is already running.");
        }
        try {
            this.getGameEngineLogger().info("Starting game " + this.getClass().getName());
            GameManager gameManager = Yggdrasil.getInstance().getModuleManager().require(GameManager.class);
            assert  gameManager != null;
            GamePopulator populator = gameManager.getPopulator();
            if(populator != null) {
                YggdrasilGameEngine.getInstance().getYggdrasilLogger().debug("Asking GamePopulator to populate game");
                List<Player> players = populator.populate();
                YggdrasilGameEngine.getInstance().getYggdrasilLogger().debug("Populator returned list of " + players.size() + " players");
                players.forEach(this::addPlayer);
            } else {
                YggdrasilGameEngine.getInstance().getYggdrasilLogger().debug("No GamePopulator is set in the GameManager. Skipping auto population");
            }

            for (GameComponent component : gameComponents) {
                if (component instanceof Listener listener) {
                    Bukkit.getPluginManager().registerEvents(listener, plugin);
                }
                component.preStart();
            }

            Bukkit.getPluginManager().registerEvents(this, plugin);

            for (GameComponent component : gameComponents) {
                component.onStart();
            }

            this.onStart();
            hasEnded = false;
            isRunning = true;
            Bukkit.getPluginManager().callEvent(new GameStartedEvent(this));
        } catch (Exception exception) {
            this.getGameEngineLogger().critical("An exception occurred while starting game "
                    + this.getClass().getName() + ". " + exception.getClass().getName());
            exception.printStackTrace();
        }
    }

    /**
     * Ends this game, unregisters its listeners, and fires {@link GameEndedEvent}.
     *
     * @param reason explanation for ending the game
     * @return {@code true} if the game was running and was ended, otherwise {@code false}
     */
    public boolean end(String reason) {
        if(!isRunning) {
            this.getGameEngineLogger().error("Attempted to call end() on a game that is not running.");
            return false;
        }
        this.getGameEngineLogger().info("Ending game " + this.getClass().getName() + " with reason: " + reason);
        HandlerList.unregisterAll(this);
        for (Trigger trigger : triggers.values()) {
            if (!trigger.isDestroyed()) {
                trigger.stop();
            }
        }
        for (GameComponent component : gameComponents) {
            try {
                if (component instanceof Listener listener) {
                    HandlerList.unregisterAll(listener);
                }
                component.onEnd(reason);
            } catch (Exception exception) {
                this.getGameEngineLogger().error("An exception occurred while calling onEnd() on game component "
                        + component.getClass().getName() + ". " + exception.getClass().getName());
                exception.printStackTrace();
            }
        }
        this.onEnd(reason);
        isRunning = false;
        hasEnded = true;
        Bukkit.getPluginManager().callEvent(new GameEndedEvent(this, reason));
        return true;
    }

    /**
     * Prepare the player for the game. This involves things like setting gamemode and giving required items.
     * The game is responsible for calling this method when spawning players into the game. It also gets called when admin commands are used to add player back into thje game
     * @param player The player to prepare
     */
    public void preparePlayer(Player player) {}

    /**
     * Checks whether this game has started and has not ended.
     *
     * @return {@code true} while this game is running
     */
    public boolean hasStarted() {
        return isRunning && !hasEnded;
    }

    /**
     * Checks whether this game has ended, distinguishing it from a game that has not started.
     *
     * @return {@code true} after this game's end lifecycle has completed
     */
    public boolean hasEnded() {
        return hasEnded;
    }

    /**
     * Checks whether this game is currently running.
     *
     * @return {@code true} if this game is running
     */
    public boolean isRunning() {
        return isRunning;
    }

    /**
     * Checks whether this game is configured to use teams.
     *
     * @return {@code true} if this game uses teams
     */
    public boolean isUsingTeams() {
        return useTeams;
    }

    /**
     * Sets the winner of this game.
     *
     * @param winner winner to record
     * @throws IllegalStateException if this game is not running
     */
    public void setWinner(GameWinner winner) {
        if(!isRunning) {
            throw new IllegalStateException("Cannot set winner on a game that is not running.");
        }

        this.winner = winner;
    }

    /**
     * Returns the recorded winner, if one has been set.
     *
     * @return the winner, or {@code null} if none has been set
     */
    public @Nullable GameWinner getWinner() {
        return winner;
    }

    /** Called after this game is loaded and assigned to the game manager. */
    protected void onLoad() {}

    /** Called when this game begins running. */
    protected void onStart() {}

    /** Called when this game ends.
     * @param reason explanation for the end of the game
     */
    protected void onEnd(String reason) {}

    /**
     * Returns whether the player UUID is currently in this game.
     *
     * @param uuid player UUID to check
     * @return {@code true} if the UUID is a game participant
     */
    public boolean isPlayerInGame(UUID uuid) {
        return players.contains(uuid);
    }

    /**
     * Returns whether the player is currently in this game.
     *
     * @param player player to check
     * @return {@code true} if the player is a game participant
     */
    public boolean isPlayerInGame(OfflinePlayer player) {
        return isPlayerInGame(player.getUniqueId());
    }

    /**
     * Returns the live list of player UUIDs currently participating in this game.
     *
     * @return the mutable player list
     */
    public List<UUID> getPlayers() {
        return players;
    }

    /**
     * Adds a player to this game and notifies listeners and components.
     *
     * @param uuid UUID of the player to add
     * @return {@code true} if the player was added, or {@code false} if already present
     */
    public boolean addPlayer(UUID uuid) {
        if(players.contains(uuid)) {
            return false;
        }
        players.add(uuid);
        this.onPlayerAdded(uuid);
        Bukkit.getPluginManager().callEvent(new GamePlayerAddedEvent(this, uuid));
        for (GameComponent component : gameComponents) {
            component.onPlayerAdded(uuid);
        }
        return true;
    }

    /**
     * Adds an offline or online player to this game by UUID.
     *
     * @param player player to add
     * @return {@code true} if the player was added, or {@code false} if already present
     */
    public boolean addPlayer(OfflinePlayer player) {
        return addPlayer(player.getUniqueId());
    }

    /**
     * Removes a player from this game and notifies listeners and components.
     *
     * @param uuid UUID of the player to remove
     * @param killer UUID of the player responsible for the removal, or {@code null} if none
     * @return {@code true} if the player was removed, or {@code false} if not present
     */
    public boolean removePlayer(UUID uuid, @Nullable UUID killer) {
        if(!players.contains(uuid)) {
            return false;
        }
        TeamManager teamManager = getTeamManager();
        AbstractTeam removedTeam = teamManager == null ? null : teamManager.getPlayerTeam(uuid);
        players.remove(uuid);
        int playerPlacement = players.size() + 1;
        int teamPlacement = 0;
        boolean teamRemoved = removedTeam != null && players.stream()
                .map(teamManager::getPlayerTeam)
                .noneMatch(removedTeam::equals);
        if (teamRemoved) {
            List<AbstractTeam> remainingTeams = new ArrayList<>();
            for (UUID remainingPlayer : players) {
                AbstractTeam team = teamManager.getPlayerTeam(remainingPlayer);
                if (team != null && !remainingTeams.contains(team)) {
                    remainingTeams.add(team);
                }
            }
            teamPlacement = remainingTeams.size() + 1;
        }
        this.onPlayerRemoved(uuid, killer);
        Bukkit.getPluginManager().callEvent(new GamePlayerRemovedEvent(this, uuid, killer, playerPlacement));
        if (teamRemoved) {
            Bukkit.getPluginManager().callEvent(new GameTeamRemovedEvent(this, removedTeam, teamPlacement));
        }
        for (GameComponent component : gameComponents) {
            component.onPlayerRemoved(uuid);
        }
        return true;
    }

    @Nullable
    private TeamManager getTeamManager() {
        if (!useTeams) {
            return null;
        }
        Yggdrasil yggdrasil = Yggdrasil.getInstance();
        if (yggdrasil == null) {
            return null;
        }
        var moduleManager = yggdrasil.getModuleManager();
        return moduleManager.isEnabled(TeamManager.class) ? moduleManager.getModule(TeamManager.class) : null;
    }

    /**
     * Removes a player from this game by UUID.
     *
     * @param player player to remove
     * @param killer UUID of the player responsible for the removal, or {@code null} if none
     * @return {@code true} if the player was removed, or {@code false} if not present
     */
    public boolean removePlayer(OfflinePlayer player, @Nullable UUID killer) {
        return removePlayer(player.getUniqueId(), killer);
    }

    /**
     * Called when a player is added to this game. This gets called before the onPlayerAdded() hook from components and before the GamePlayerAddedEvent is fired.
     * @param uuid UUID of the player added
     */
    protected void onPlayerAdded(UUID uuid) {}

    /**
     * Called when a player is removed from this game. This gets called before the onPlayerRemoved() hook from components and before the GamePlayerRemovedEvent is fired.
     * @param uuid UUID of the player removed
     * @param killer The UUID of the player responsible for the removal, or {@code null} if none
     */
    protected void onPlayerRemoved(UUID uuid, @Nullable UUID killer) {}

    /**
     * Returns the game engine's logger.
     *
     * @return the game engine logger
     */
    public YggdrasilLogger getGameEngineLogger() {
        return YggdrasilGameEngine.getInstance().getYggdrasilLogger();
    }

    /**
     * Returns the registered game manager.
     *
     * @return the game manager, or {@code null} if it is unavailable
     */
    public GameManager getGameManager() {
        return Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class);
    }

    /**
     * Returns the live list of components attached to this game.
     *
     * @return the mutable component list
     */
    public List<GameComponent> getGameComponents() {
        return gameComponents;
    }

    /**
     * Registers a trigger by its identifier. Identifiers are case-insensitive.
     *
     * @param trigger trigger to register
     * @throws IllegalArgumentException if another trigger already uses its identifier
     */
    public void addTrigger(Trigger trigger) {
        Objects.requireNonNull(trigger, "trigger");
        String key = trigger.getId().toLowerCase(Locale.ROOT);
        if (triggers.containsKey(key)) {
            throw new IllegalArgumentException("A trigger with id '" + trigger.getId() + "' is already registered.");
        }
        trigger.registerWithGame(this);
        triggers.put(key, trigger);
    }

    /** Returns the trigger registered with the supplied identifier, or {@code null}. */
    public @Nullable Trigger getTrigger(String id) {
        if (id == null) {
            return null;
        }
        return triggers.get(id.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Stops and removes the trigger registered with the supplied identifier.
     * Identifiers are case-insensitive.
     *
     * @param id trigger identifier
     * @return {@code true} if a trigger was removed
     */
    public boolean removeTrigger(String id) {
        Trigger trigger = getTrigger(id);
        return trigger != null && removeTrigger(trigger);
    }

    /**
     * Stops and removes the supplied trigger instance if it is registered with this game.
     *
     * @param trigger trigger instance to remove
     * @return {@code true} if this exact trigger instance was removed
     */
    public boolean removeTrigger(Trigger trigger) {
        Objects.requireNonNull(trigger, "trigger");
        String key = trigger.getId().toLowerCase(Locale.ROOT);
        if (triggers.get(key) != trigger) {
            return false;
        }
        trigger.stop();
        boolean removed = triggers.remove(key, trigger);
        if (removed) {
            trigger.unregisterFromGame(this);
        }
        return removed;
    }

    /** Returns an immutable snapshot of the game's registered triggers. */
    public List<Trigger> getTriggers() {
        return List.copyOf(triggers.values());
    }

    /**
     * Returns the component assignable to the requested class, or {@code null}.
     *
     * @param <T> requested component type
     * @param componentClass component class to look up
     * @return matching component, or {@code null} if none is attached
     */
    public <T extends GameComponent> T getGameComponent(Class<T> componentClass) {
        Objects.requireNonNull(componentClass, "componentClass");
        for (GameComponent component : gameComponents) {
            if (componentClass.isInstance(component)) {
                return componentClass.cast(component);
            }
        }
        return null;
    }

    /**
     * Returns the component assignable to the requested class as an {@link Optional}.
     *
     * @param <T> requested component type
     * @param componentClass component class to look up
     * @return optional containing a matching component, or empty if none is attached
     */
    public <T extends GameComponent> Optional<T> getGameComponentOptional(Class<T> componentClass) {
        Objects.requireNonNull(componentClass, "componentClass");
        for (GameComponent component : gameComponents) {
            if (componentClass.isInstance(component)) {
                return Optional.of(componentClass.cast(component));
            }
        }
        return Optional.empty();
    }

    /**
     * Unregisters and removes a component through the debug command, invoking its cleanup hook first.
     *
     * @param component component to unload
     * @return {@code true} if the component was attached and removed
     * @throws IllegalArgumentException if the component belongs to another game
     */
    public boolean debugUnloadGameComponent(GameComponent component) {
        Objects.requireNonNull(component, "component");
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Game components can only be debug-unloaded on the server's main thread.");
        }
        if (component.getGame() != this) {
            throw new IllegalArgumentException("Cannot unload a game component owned by another game.");
        }
        if (!gameComponents.contains(component)) {
            return false;
        }

        if (component instanceof Listener listener) {
            HandlerList.unregisterAll(listener);
        }
        try {
            component.onDebugUnload();
        } finally {
            gameComponents.remove(component);
        }
        return true;
    }

    /**
     * Constructs and attaches a component of the requested type.
     * The component must have a constructor accepting this game's type and components
     * can only be attached before the game is loaded.
     *
     * @param componentClass component implementation to construct
     * @param <T> component type
     * @return the newly attached component
     * @throws NullPointerException if {@code componentClass} is {@code null}
     * @throws IllegalStateException if the game is loaded, a compatible component already exists,
     *                                or the component cannot be instantiated
     */
    protected <T extends GameComponent> T addGameComponent(Class<T> componentClass) {
        Objects.requireNonNull(componentClass, "componentClass");

        // Ensure we have not yet called load
        if(loaded) {
            throw new IllegalStateException("Cannot add game components after the game has been loaded.");
        }

        // Ensure not already loaded
        for (GameComponent component : gameComponents) {
            if (componentClass.isInstance(component)) {
                throw new IllegalStateException("Game component of type " + componentClass.getName() + " is already loaded.");
            }
        }

        // Instantiate and add the component
        T component;
        try {
            component = componentClass.getDeclaredConstructor(Game.class).newInstance(this);
            gameComponents.add(component);
            this.getGameEngineLogger().info("Attaching game component " + componentClass.getName());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not instantiate game component of type " + componentClass.getName(), exception);
        }
        return component;
    }

    public Random getRandom() {
        return random;
    }

    public void setRandom(Random random) {
        this.random = random;
    }
}
