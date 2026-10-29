# Team manager

`TeamManager`, `AbstractTeam`, and `AbstractTeamProvider` are in `net.novauniverse.yggdrasil.module.modules.team`. Yggdrasil registers a `TeamManager` during core startup. A consuming plugin can retrieve it from the module manager and attach a provider that supplies the teams for its game:

```java
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeamProvider;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;

public final class GameSetup {
    public void configure(AbstractTeamProvider myTeamProvider) {
        TeamManager teamManager = Yggdrasil.getInstance().getModuleManager()
                .getModule(TeamManager.class);
        teamManager.setTeamProvider(myTeamProvider);
    }
}
```

The manager is registered by Yggdrasil, so a consumer should retrieve it rather than register another instance. The provider and team implementations are owned by the consuming plugin/game. `TeamManager` has no default provider: before one is set, `getTeams()` returns an empty list and player/team queries find no matches.

## Providing teams

Extend `AbstractTeamProvider` and return the current teams from `getTeams()`. The manager asks the provider for teams on each query; it does not cache or enforce membership rules. Keep the provider's team list and each team's member data consistent with your game's state.

```java
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeamProvider;

import java.util.List;

public final class GameTeamProvider extends AbstractTeamProvider {
    private final List<AbstractTeam> teams;

    public GameTeamProvider(List<AbstractTeam> teams) {
        this.teams = teams;
    }

    @Override
    public List<AbstractTeam> getTeams() {
        return teams;
    }
}
```

Implement `AbstractTeam` for each game team. Its constructor takes a stable UUID, and the subclass must provide its member UUIDs, Adventure text color, Bukkit dye color, and display name:

```java
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.DyeColor;

import java.util.List;
import java.util.UUID;

public final class GameTeam extends AbstractTeam {
    private final List<UUID> members;
    private final String displayName;
    private final TextColor textColor;
    private final DyeColor dyeColor;

    public GameTeam(UUID id, List<UUID> members, String displayName,
                    TextColor textColor, DyeColor dyeColor) {
        super(id);
        this.members = List.copyOf(members);
        this.displayName = displayName;
        this.textColor = textColor;
        this.dyeColor = dyeColor;
    }

    @Override
    public List<UUID> getMembers() { return members; }

    @Override
    public TextColor getTextColor() { return textColor; }

    @Override
    public DyeColor getDyeColor() { return dyeColor; }

    @Override
    public String getDisplayName() { return displayName; }
}
```

The example copies its member list to make it immutable. A game with changing rosters can instead return a current snapshot from `getMembers()`. The API does not enforce that a player belongs to only one team. If a UUID appears in multiple teams, `getPlayerTeam` returns the first matching team in the provider's list.

## Querying teams

`TeamManager` provides these queries:

- `getTeams()` returns the provider's list, or an empty list if no provider is set.
- `getPlayerTeam(UUID)` and `getPlayerTeam(OfflinePlayer)` return the first team containing that player, or `null` (`@Nullable`) if none is found.
- `getTeamsWithOnlineMembers()` returns the teams that currently have one or more online members.
- `getTeamProvider()` returns the configured provider, or `null` if none has been set; `setTeamProvider(...)` replaces it.

`AbstractTeam` provides member and online-player helpers:

- `getUuid()` returns the team's identity UUID; `equals` compares teams by UUID and also accepts a UUID for comparison.
- `size()` returns the number of UUID entries in `getMembers()`.
- `isMember(UUID)` and `isMember(OfflinePlayer)` check membership.
- `getOnlinePlayers()` returns the online players whose UUIDs are members; `hasOnlineMembers()` checks whether that list is non-empty.
- `getRandomOnlineMember()` returns a random online member, or `null` if there are no online members.

It also provides messaging helpers for online members: `broadcastMessage(TextComponent)`, `sendActionBarMessage(TextComponent)`, `sentTitleMessage(...)`, and `playSound(...)`. The sound overloads default volume and pitch to `1.0f`; title timing parameters are in ticks (converted using 50 milliseconds per tick). These methods only target online team members at the time of the call.

## Threading and game ownership

These helpers query Bukkit's online-player state and send messages, titles, or sounds to players. Call them on the server thread. The game/plugin remains responsible for creating, updating, and removing teams, assigning players, and detaching or replacing its provider when its game ends or its plugin shuts down. `TeamManager` does not own or clean up provider resources.


