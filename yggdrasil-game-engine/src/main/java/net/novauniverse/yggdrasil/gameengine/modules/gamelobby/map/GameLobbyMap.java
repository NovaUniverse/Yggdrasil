package net.novauniverse.yggdrasil.gameengine.modules.gamelobby.map;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.utils.LocationData;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.Objects;

/**
 * Immutable lobby-map configuration, including a defensive copy of its source JSON metadata.
 *
 * @param name logical lobby-map name
 * @param templateFile world-template file or directory
 * @param spawnLocation world-independent lobby spawn location
 * @param worldBorder optional world-border center and size
 * @param tpBackY optional minimum height below which players are returned to spawn
 * @param lockTime optional fixed world time
 * @param countdown optional lobby countdown configuration
 * @param rawMapData source JSON metadata, copied on construction and access
 */
public record GameLobbyMap(String name, File templateFile, LocationData spawnLocation,
						   @Nullable WorldBorderData worldBorder, @Nullable Double tpBackY,
						   @Nullable Integer lockTime, @Nullable Integer countdown, JsonObject rawMapData) {
	/** Validates the configuration and defensively copies mutable location and JSON values. */
	public GameLobbyMap {
		String normalizedName = Objects.requireNonNull(name, "name").trim();
		if (normalizedName.isEmpty()) {
			throw new IllegalArgumentException("Map name cannot be blank.");
		}
		name = normalizedName;
		Objects.requireNonNull(templateFile, "templateFile");
		if (tpBackY != null && !Double.isFinite(tpBackY)) {
			throw new IllegalArgumentException("tpBackY must be finite.");
		}
		spawnLocation = Objects.requireNonNull(spawnLocation, "spawnLocation").clone();
		rawMapData = Objects.requireNonNull(rawMapData, "rawMapData").deepCopy();
	}

	/**
	 * Returns an independent copy of the lobby spawn location.
	 *
	 * @return cloned spawn location
	 */
	@Override
	public LocationData spawnLocation() {
		return spawnLocation.clone();
	}

	/**
	 * Returns a deep copy of the source map JSON.
	 *
	 * @return deep copy of the map definition
	 */
	@Override
	public JsonObject rawMapData() {
		return rawMapData.deepCopy();
	}

	/**
	 * World-border center and size configured by a lobby map.
	 *
	 * @param x horizontal center coordinate
	 * @param z horizontal center coordinate
	 * @param size positive border diameter
	 */
	public record WorldBorderData(double x, double z, double size) {
		/** Validates that the world-border center and size are finite and that the size is positive. */
		public WorldBorderData {
			if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(size) || size <= 0) {
				throw new IllegalArgumentException("World-border coordinates must be finite and size must be positive.");
			}
		}
	}
}
