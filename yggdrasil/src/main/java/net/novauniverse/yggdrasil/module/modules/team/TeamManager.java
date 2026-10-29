package net.novauniverse.yggdrasil.module.modules.team;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.OfflinePlayer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class TeamManager extends YggdrasilModule {
    private AbstractTeamProvider teamProvider;

    public TeamManager() {
        super("team_manager");
    }

    public void setTeamProvider(AbstractTeamProvider teamProvider) {
        this.teamProvider = teamProvider;
    }

    public AbstractTeamProvider getTeamProvider() {
        return teamProvider;
    }

    public List<AbstractTeam> getTeams() {
        if(teamProvider == null) {
            return List.of();
        }
        return teamProvider.getTeams();
    }

    @Nullable
    public AbstractTeam getPlayerTeam(UUID uuid) {
         return getTeams().stream().filter(t -> t.isMember(uuid)).findFirst().orElse(null);
    }

    @Nullable
    public AbstractTeam getPlayerTeam(OfflinePlayer player) {
        return getPlayerTeam(player.getUniqueId());
    }

    public List<AbstractTeam> getTeamsWithOnlineMembers() {
        return getTeams().stream().filter(AbstractTeam::hasOnlineMembers).toList();
    }
}
