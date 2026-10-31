package net.novauniverse.yggdrasil.gameengine.modules.gamelobby.map;

import org.jetbrains.annotations.Nullable;

/** Strategy that selects the lobby map to load when {@link net.novauniverse.yggdrasil.gameengine.modules.gamelobby.GameLobby} enables. */
public interface GameLobbyMapPicker {
    /**
     * Selects a lobby map.
     *
     * @return the selected map, or {@code null} if no map is available
     */
    @Nullable GameLobbyMap pickMap();
}
