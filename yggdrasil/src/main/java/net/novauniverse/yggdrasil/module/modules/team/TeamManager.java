package net.novauniverse.yggdrasil.module.modules.team;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.OfflinePlayer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Provides access to the configured team provider and player/team queries. */
public class TeamManager extends YggdrasilModule {
    private AbstractTeamProvider teamProvider;

    /** Creates the team manager module. */
    public TeamManager() {
        super("team_manager");
    }

    /**
     * Sets the provider used to supply teams.
     *
     * @param teamProvider provider used to supply teams
     */
    public void setTeamProvider(AbstractTeamProvider teamProvider) {
        this.teamProvider = teamProvider;
    }

    /**
     * Returns the configured team provider, or {@code null} if none has been set.
     *
     * @return configured provider, or {@code null}
     */
    public AbstractTeamProvider getTeamProvider() {
        return teamProvider;
    }

    /**
     * Returns all teams from the provider, or an empty list if no provider is configured.
     *
     * @return teams supplied by the configured provider
     */
    public List<AbstractTeam> getTeams() {
        if(teamProvider == null) {
            return List.of();
        }
        return teamProvider.getTeams();
    }

    /**
     * Checks whether the player with the given UUID is on a team.
     * @param uuid player UUID
     * @return true if the player is on a team, false otherwise
     */
    public boolean hasTeam(UUID uuid) {
        return getPlayerTeam(uuid) != null;
    }

    /**
     * Check whether the given player is on a team.
     * @param player player to check
     * @return true if the player is on a team, false otherwise
     */
    public boolean hasTeam(OfflinePlayer player) {
        return getPlayerTeam(player) != null;
    }

    /**
     * Returns the team containing the player UUID, or {@code null} if the player is not on a team.
     *
     * @param uuid player UUID
     * @return matching team, or {@code null}
     */
    @Nullable
    public AbstractTeam getPlayerTeam(UUID uuid) {
         return getTeams().stream().filter(t -> t.isMember(uuid)).findFirst().orElse(null);
    }

    /**
     * Returns the team containing the player, or {@code null} if the player is not on a team.
     *
     * @param player player to look up
     * @return matching team, or {@code null}
     */
    @Nullable
    public AbstractTeam getPlayerTeam(OfflinePlayer player) {
        return getPlayerTeam(player.getUniqueId());
    }

    /**
     * Returns only teams that currently have online members.
     *
     * @return teams with at least one online member
     */
    public List<AbstractTeam> getTeamsWithOnlineMembers() {
        return getTeams().stream().filter(AbstractTeam::hasOnlineMembers).toList();
    }

    /**
     * Get a team by the provided team id, or {@code null} the team does not exist
     * @param teamId Team id to get
     * @return team with the provided id, or {@code null}
     */
    @Nullable
    public AbstractTeam getTeamById(UUID teamId) {
        return getTeams().stream().filter(t -> t.isMember(teamId)).findFirst().orElse(null);
    }

    public boolean isInSameTeam(UUID player1, UUID player2) {
        AbstractTeam team1 = getPlayerTeam(player1);
        AbstractTeam team2 = getPlayerTeam(player2);
        return team1 != null && team1.equals(team2);
    }

    public boolean isInSameTeam(OfflinePlayer player1, OfflinePlayer player2) {
        return isInSameTeam(player1.getUniqueId(), player2.getUniqueId());
    }
}
