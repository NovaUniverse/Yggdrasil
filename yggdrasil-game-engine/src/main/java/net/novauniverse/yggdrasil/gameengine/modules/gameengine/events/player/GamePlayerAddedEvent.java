package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.player;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameEvent;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

/** Event fired after a player has been added to a game. */
public class GamePlayerAddedEvent extends GameEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID uuid;

    /**
     * Creates an event for a player added to the given game.
     *
     * @param game game the player joined
     * @param uuid UUID of the added player
     */
    public GamePlayerAddedEvent(Game game, UUID uuid) {
        super(game);
        this.uuid = uuid;
    }

    /** {@inheritDoc} */
    @Override
    public @NonNull HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Returns the handler list used by Bukkit to register listeners for this event.
     *
     * @return this event's handler list
     */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    /**
     * Returns the UUID of the player who was added.
     *
     * @return UUID of the added player
     */
    public UUID getUuid() {
        return uuid;
    }
}
