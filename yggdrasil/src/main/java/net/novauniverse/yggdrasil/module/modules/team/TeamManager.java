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

    /** Sets the provider used to supply teams. */
    public void setTeamProvider(AbstractTeamProvider teamProvider) {
        this.teamProvider = teamProvider;
    }

    /** Returns the configured team provider, or {@code null} if none has been set. */
    public AbstractTeamProvider getTeamProvider() {
        return teamProvider;
    }

    /** Returns all teams from the provider, or an empty list if no provider is configured. */
    public List<AbstractTeam> getTeams() {
        if(teamProvider == null) {
            return List.of();
        }
        return teamProvider.getTeams();
    }

    /** Returns the team containing the player UUID, or {@code null} if the player is not on a team. */
    @Nullable
    public AbstractTeam getPlayerTeam(UUID uuid) {
         return getTeams().stream().filter(t -> t.isMember(uuid)).findFirst().orElse(null);
    }

    /** Returns the team containing the player, or {@code null} if the player is not on a team. */
    @Nullable
    public AbstractTeam getPlayerTeam(OfflinePlayer player) {
        return getPlayerTeam(player.getUniqueId());
    }

    /** Returns only teams that currently have online members. */
    public List<AbstractTeam> getTeamsWithOnlineMembers() {
        return getTeams().stream().filter(AbstractTeam::hasOnlineMembers).toList();
    }
}
