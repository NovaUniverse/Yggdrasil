package net.novauniverse.yggdrasil.module.modules.team;

import org.bukkit.event.Listener;

import java.util.List;

/**
 * Team provider is an abstract class that provides a list of teams. It is used by the TeamManager to get the list of teams.
 */
public abstract class AbstractTeamProvider {
    public abstract List<AbstractTeam> getTeams();
}
