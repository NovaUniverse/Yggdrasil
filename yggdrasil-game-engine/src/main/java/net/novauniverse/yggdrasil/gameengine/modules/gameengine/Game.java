package net.novauniverse.yggdrasil.gameengine.modules.gameengine;

import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameEndedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GamePlayerAddedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GamePlayerRemovedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameStartedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner.GameWinner;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Base type for a game managed by {@link GameManager}.
 * Games implements Listener by default and are automatically registered on start and unregister on stop.
 */
public abstract class Game implements Listener {
    private final Plugin plugin;
    private boolean isRunning = false;
    private boolean loaded = false;
    private boolean useTeams = false;
    private @Nullable GameWinner winner = null;
    private final List<UUID> players = new ArrayList<>();
    private final List<GameComponent> gameComponents = new ArrayList<>();

    /**
     * Creates a game associated with the given plugin.
     *
     * @param plugin plugin used to register this game's listeners and resources
     * @param useTeams whether this game uses teams
     */
    public Game(Plugin plugin, boolean useTeams) {
        this.plugin = plugin;
        this.useTeams = useTeams;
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
        this.gameComponents.forEach(c -> {
            try {
                c.onLoad();
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling onLoad() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });
        this.onLoad();
        loaded = true;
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
        this.getGameEngineLogger().info("Starting game " + this.getClass().getName());

        this.gameComponents.forEach(c -> {
            try {
                if(c instanceof Listener) {
                    Bukkit.getPluginManager().registerEvents((Listener) c, this.plugin);
                }
                c.preStart();
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling preStart() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });

        Bukkit.getPluginManager().registerEvents(this, this.plugin);

        this.gameComponents.forEach(c -> {
            try {
                if(c instanceof Listener) {
                    Bukkit.getPluginManager().registerEvents((Listener) c, this.plugin);
                }
                c.onStart();
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling onStart() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });

        this.onStart();
        isRunning = true;
        GameStartedEvent event = new GameStartedEvent(this);
        Bukkit.getPluginManager().callEvent(event);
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
        this.gameComponents.forEach(c -> {
            try {
                if(c instanceof Listener) {
                    HandlerList.unregisterAll((Listener) c);
                }
                c.onEnd(reason);
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling onEnd() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });
        this.onEnd(reason);
        isRunning = false;
        GameEndedEvent event = new GameEndedEvent(this, reason);
        Bukkit.getPluginManager().callEvent(event);
        return true;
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
        GamePlayerAddedEvent event = new GamePlayerAddedEvent(this, uuid);
        Bukkit.getPluginManager().callEvent(event);
        this.gameComponents.forEach(c -> {
            try {
                c.onPlayerAdded(uuid);
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling onPlayerAdded() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });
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
        players.remove(uuid);
        GamePlayerRemovedEvent event = new GamePlayerRemovedEvent(this, uuid, killer);
        Bukkit.getPluginManager().callEvent(event);
        this.gameComponents.forEach(c -> {
            try {
                c.onPlayerRemoved(uuid);
            } catch (Exception e) {
                this.getGameEngineLogger().error("An exception occurred while calling onPlayerRemoved() on game component " + c.getClass().getName() + ". " + e.getClass().getName());
                e.printStackTrace();
            }
        });
        return true;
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
     * Returns the game engine's logger.
     *
     * @return the game engine logger
     */
    public YggdrasilLogger getGameEngineLogger() {
        return YggdrasilGameEngine.getInstance().getYggdrasilLogger();
    }

    /**
     * Returns the live list of components attached to this game.
     *
     * @return the mutable component list
     */
    public List<GameComponent> getGameComponents() {
        return gameComponents;
    }

    /** Returns the component assignable to the requested class, or {@code null}. */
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
}
