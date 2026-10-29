package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/** Base class for events associated with a game. */
public abstract class GameEvent extends Event {
    private final Game game;

    /**
     * Creates an event for the specified game.
     *
     * @param game game associated with this event
     */
    public GameEvent(Game game) {
        this.game = game;
    }

    /**
     * Returns the game associated with this event.
     *
     * @return the associated game
     */
    public Game getGame() {
        return game;
    }

    /**
     * Returns the handler list for this event type.
     *
     * @return this event type's handler list
     */
    public abstract HandlerList getHandlers();
}
