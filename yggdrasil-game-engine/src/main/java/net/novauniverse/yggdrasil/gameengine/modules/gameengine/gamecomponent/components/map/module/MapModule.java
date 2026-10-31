package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;

import java.util.UUID;

/**
 * Base class for behavior configured on a selected map in a game.
 * Map modules are constructed from their map JSON object and receive lifecycle and player callbacks through
 * {@link net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap}.
 * Implementations that also implement Bukkit's {@link org.bukkit.event.Listener} are registered for events
 * while their game is running.
 */
public abstract class MapModule {
    private final Game game;
    private final JsonObject rawConfiguration;

    /**
     * Creates a map module associated with the specified game and configuration.
     *
     * @param game game that owns the module
     * @param configuration module-specific JSON configuration
     */
    public MapModule(Game game, JsonObject configuration) {
        this.game = game;
        this.rawConfiguration = configuration;
    }

    /**
     * Called while the game is starting, after the owning {@code GameMap} component's start setup and before the
     * owning {@code Game}'s {@code onStart()} hook.
     */
    public void onStart() {}

    /**
     * Called while the game is ending, after this module's event listeners are unregistered and before the owning
     * {@code Game}'s {@code onEnd(String)} hook.
     * @param reason explanation for ending the game
     */
    public void onEnd(String reason) {}

    /**
     * Called when a player is added to the game. This is called after player gets added to the player array.
     * @param uuid The {@link UUID} of the player that was added to the game.
     */
    public void onPlayerAdded(UUID uuid) {}

    /**
     * Called when the owning plugin is disabled.
     */
    public void onDisable() {}

    /**
     * Called when a player is removed from the game. This is called after player gets removed from the player array.
     * @param uuid The {@link UUID} of the player that was removed from the game.
     */
    public void onPlayerRemoved(UUID uuid) {}

    /**
     * Returns the game that owns this map module.
     *
     * @return the owning game
     */
    public Game getGame() {
        return game;
    }

    /**
     * Returns the raw JSON configuration used to create this map module.
     *
     * @return the configuration object passed to the constructor
     */
    public JsonObject getRawConfiguration() {
        return rawConfiguration;
    }
}
