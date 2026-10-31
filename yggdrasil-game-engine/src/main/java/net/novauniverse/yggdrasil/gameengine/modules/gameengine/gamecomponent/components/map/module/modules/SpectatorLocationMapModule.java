package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.utils.LocationData;

/**
 * Map module to store a spectator location. Used to provide a location for spectators in a game.
 * The game itself is responsible for teleporting spectators to this location when they join the game or are eliminated.
 */
public class SpectatorLocationMapModule extends MapModule {
    private final LocationData location;

    public SpectatorLocationMapModule(Game game, JsonObject configuration) {
        super(game, configuration);

        if(!configuration.has("location") || !configuration.get("location").isJsonObject()) {
            throw new IllegalArgumentException("SpectatorLocation module requires a 'location' object in its configuration.");
        }

        this.location = LocationData.fromJsonObject(configuration.getAsJsonObject("location"));
    }

    public LocationData getLocation() {
        return location;
    }
}
