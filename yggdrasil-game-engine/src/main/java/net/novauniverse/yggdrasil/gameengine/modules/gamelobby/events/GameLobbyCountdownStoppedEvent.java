package net.novauniverse.yggdrasil.gameengine.modules.gamelobby.events;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/** Event fired when a running lobby countdown is interrupted before it starts the game. */
public final class GameLobbyCountdownStoppedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    /** Creates an event for an interrupted lobby countdown. */
    public GameLobbyCountdownStoppedEvent() {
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

