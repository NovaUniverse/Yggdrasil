package net.novauniverse.yggdrasil.module.modules.team;

import java.util.List;

/**
 * Team provider is an abstract class that provides a list of teams. It is used by the TeamManager to get the list of teams.
 */
public abstract class AbstractTeamProvider {
    /** Creates a team provider. */
    public AbstractTeamProvider() {
    }

    /**
     * Returns the teams currently provided to the team manager.
     *
     * @return teams available to the team manager
     */
    public abstract List<AbstractTeam> getTeams();
}
