package net.novauniverse.yggdrasil.gameengine.modules.gamelobby.events;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/** Event fired after the lobby countdown successfully starts. */
public final class GameLobbyCountdownStartedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final long countdownMilliseconds;

    /**
     * Creates an event for a successfully started lobby countdown.
     *
     * @param countdownMilliseconds countdown's configured duration in milliseconds
     */
    public GameLobbyCountdownStartedEvent(long countdownMilliseconds) {
        if (countdownMilliseconds < 0) {
            throw new IllegalArgumentException("Countdown duration must not be negative.");
        }
        this.countdownMilliseconds = countdownMilliseconds;
    }

    /**
     * Returns the countdown's configured duration.
     *
     * @return countdown duration in milliseconds
     */
    public long getCountdownMilliseconds() {
        return countdownMilliseconds;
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

