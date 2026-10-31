package net.novauniverse.yggdrasil.gameengine.modules.gamelobby.map;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.utils.LocationData;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.Objects;

/** Immutable lobby-map configuration, including a defensive copy of its source JSON metadata. */
public record GameLobbyMap(String name, File templateFile, LocationData spawnLocation,
						   @Nullable WorldBorderData worldBorder, @Nullable Double tpBackY,
						   @Nullable Integer lockTime, @Nullable Integer countdown, JsonObject rawMapData) {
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

	@Override
	public LocationData spawnLocation() {
		return spawnLocation.clone();
	}

	@Override
	public JsonObject rawMapData() {
		return rawMapData.deepCopy();
	}

	/** World-border center and size configured by a lobby map. */
	public record WorldBorderData(double x, double z, double size) {
		public WorldBorderData {
			if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(size) || size <= 0) {
				throw new IllegalArgumentException("World-border coordinates must be finite and size must be positive.");
			}
		}
	}
}
