package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.game;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner.GameWinner;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;

/** Event fired after a game has ended. */
public class GameEndedEvent extends GameEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final String reason;

    /**
     * Creates an end event for the given game.
     *
     * @param game game that ended
     * @param reason explanation for ending the game
     */
    public GameEndedEvent(Game game, String reason) {
        super(game);
        this.reason = reason;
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
     * Returns the explanation provided when the game ended.
     *
     * @return the end reason
     */
    public String getReason() {
        return reason;
    }

    /**
     * Returns the winner recorded for the game when the event is observed.
     *
     * @return the recorded winner, or {@code null} if none was set
     */
    public @Nullable GameWinner getWinner() {
        return getGame().getWinner();
    }
}
