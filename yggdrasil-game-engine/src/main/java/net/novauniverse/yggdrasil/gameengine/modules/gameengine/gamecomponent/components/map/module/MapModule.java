package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;

import java.util.UUID;

/** Base class for behavior attached to a map in a minigame. */
public abstract class MapModule {
    private final Game game;
    private final JsonObject rawConfiguration;

    /** Creates a map module associated with the specified game. */
    public MapModule(Game game, JsonObject configuration) {
        this.game = game;
        this.rawConfiguration = configuration;
    }

    /**
     * Called when game is started. This is called after the onStart() method of the game itself, so components can be used to set up the game after it is started.
     */
    public void onStart() {}

    /**
     * Called when game is ended. This is called after the onEnd() method of the game itself, so components can be used to clean up the game after it is ended.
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

    /** Returns the game that owns this map module. */
    public Game getGame() {
        return game;
    }

    /**
     * @return the raw JSON configuration used to create this map module. This is the same configuration that was passed to the constructor of this module.
     */
    public JsonObject getRawConfiguration() {
        return rawConfiguration;
    }
}
