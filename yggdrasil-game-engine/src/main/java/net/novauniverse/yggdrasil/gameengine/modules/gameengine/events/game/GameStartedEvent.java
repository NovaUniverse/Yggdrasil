package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameEvent;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/** Event fired after a game has started. */
public class GameStartedEvent extends GameEvent {
    private static final HandlerList HANDLERS = new HandlerList();

    /**
     * Creates a start event for the given game.
     *
     * @param game game that has started
     */
    public GameStartedEvent(Game game) {
        super(game);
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
}
