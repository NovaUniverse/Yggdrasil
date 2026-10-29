package net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner;

import java.util.UUID;

/** A game winner represented by a player's UUID. */
public class PlayerWinner implements GameWinner {
    private final UUID uuid;

    /**
     * Creates a winner value for the specified player.
     *
     * @param uuid UUID of the winning player
     */
    public PlayerWinner(UUID uuid) {
        this.uuid = uuid;
    }

    /**
     * Returns the UUID of the winning player.
     *
     * @return UUID of the winning player
     */
    public UUID getUuid() {
        return uuid;
    }
}
