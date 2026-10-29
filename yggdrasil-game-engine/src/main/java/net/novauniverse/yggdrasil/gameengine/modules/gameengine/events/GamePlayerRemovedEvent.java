package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Event fired after a player has been removed from a game. */
public class GamePlayerRemovedEvent extends GameEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID uuid;
    private final @Nullable UUID killer;

    /**
     * Creates an event for a player removed from the given game.
     *
     * @param game game the player left
     * @param uuid UUID of the removed player
     * @param killer UUID of the player responsible for the removal, or {@code null} if none
     */
    public GamePlayerRemovedEvent(Game game, UUID uuid, @Nullable UUID killer) {
        super(game);
        this.uuid = uuid;
        this.killer = killer;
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
     * Returns the UUID of the player who was removed.
     *
     * @return UUID of the removed player
     */
    public UUID getUuid() {
        return uuid;
    }

    /**
     * Returns the UUID of the player responsible for the removal, if known.
     *
     * @return the killer UUID, or {@code null} if there was no known killer
     */
    public @Nullable UUID getKiller() {
        return killer;
    }
}
