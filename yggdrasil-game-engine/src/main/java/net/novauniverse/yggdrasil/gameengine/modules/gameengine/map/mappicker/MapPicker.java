package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import org.jspecify.annotations.Nullable;

/**
 * Interface for picking a map from the available maps in the {@link net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.MapRepository}.
 */
public interface MapPicker {
    /**
     * Picks a map from the available maps in the {@link net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.MapRepository}.
     * @return The picked map, or {@code null} if no maps are available.
     */
    @Nullable GameMapData pickMap();
}
