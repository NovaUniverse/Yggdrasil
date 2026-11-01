package net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.team;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.events.GameEvent;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

public class GameTeamRemovedEvent extends GameEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final AbstractTeam team;
    private final int placement;

    public GameTeamRemovedEvent(Game game, AbstractTeam team, int placement) {
        super(game);
        this.team = team;
        this.placement = placement;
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

    public AbstractTeam getTeam() {
        return team;
    }

    public int getPlacement() {
        return placement;
    }
}
