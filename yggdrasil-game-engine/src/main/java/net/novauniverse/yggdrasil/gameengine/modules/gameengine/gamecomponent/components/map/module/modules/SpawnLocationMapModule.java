package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.utils.LocationData;
import org.bukkit.DyeColor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Map module to store spawn location data. Used to provide spawn locations for players and teams in a game.
 */
public class SpawnLocationMapModule extends MapModule {
    private final List<ConfiguredSpawnLocation> spawnLocations = new ArrayList<>();
    private final boolean onePerTeam;
    private final int size;

    /**
     * Creates the module and parses spawn locations and related settings from its JSON configuration.
     *
     * @param game game that owns the module
     * @param configuration module configuration with a required {@code locations} array
     * @throws IllegalArgumentException if the locations or optional settings are invalid
     */
    public SpawnLocationMapModule(Game game, JsonObject configuration) {
        super(game, configuration);
        // Required: list locations, each with a location and optional color
        if(!configuration.has("locations") || !configuration.get("locations").isJsonArray()) {
            throw new IllegalArgumentException("SpawnLocations module requires a 'locations' array in its configuration.");
        }
        configuration.getAsJsonArray("locations").forEach(element -> {
            if(!element.isJsonObject()) {
                throw new IllegalArgumentException("Each spawn location must be a JSON object.");
            }
            LocationData location = LocationData.fromJsonObject(element.getAsJsonObject());
            DyeColor color = null;
            if(element.getAsJsonObject().has("color")) {
                String colorString = element.getAsJsonObject().get("color").getAsString();
                try {
                    color = DyeColor.valueOf(colorString.toUpperCase());
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Invalid color '" + colorString + "' for spawn location. Must be a valid DyeColor.");
                }
            }

            spawnLocations.add(new ConfiguredSpawnLocation(location, color));
        });

        // Optional: boolean one_per_team, default false
        this.onePerTeam = configuration.has("one_per_team") && configuration.get("one_per_team").getAsBoolean();

        // Optional: int size, default 1, represent total width of spawn area, used for cages
        this.size = configuration.has("size") ? configuration.get("size").getAsInt() : 1;
    }

    /**
     * Returns the mutable configured spawn-location list, including optional team colors.
     *
     * @return configured spawn locations
     */
    public List<ConfiguredSpawnLocation> getSpawnLocations() {
        return spawnLocations;
    }

    /**
     * Returns whether the configuration assigns one spawn location per team.
     *
     * @return {@code true} when one location is intended for each team
     */
    public boolean isOnePerTeam() {
        return onePerTeam;
    }

    /**
     * Returns the configured spawn-area interior width used when constructing cages.
     *
     * @return configured interior width
     */
    public int getSize() {
        return size;
    }

    /**
     * A spawn location with an optional team dye color.
     *
     * @param location world-independent location data
     * @param color optional team color associated with this spawn
     */
    public record ConfiguredSpawnLocation(LocationData location, @Nullable DyeColor color) { }
}
