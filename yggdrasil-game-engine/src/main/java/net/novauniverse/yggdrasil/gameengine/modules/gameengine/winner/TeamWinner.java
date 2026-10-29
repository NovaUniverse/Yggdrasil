package net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner;

import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;

/** A game winner represented by a team. */
public class TeamWinner implements GameWinner{
    private final AbstractTeam team;

    /**
     * Creates a winner value for the specified team.
     *
     * @param team winning team
     */
    public TeamWinner(AbstractTeam team) {
        this.team = team;
    }

    /**
     * Returns the winning team.
     *
     * @return the winning team
     */
    public AbstractTeam getTeam() {
        return team;
    }
}
