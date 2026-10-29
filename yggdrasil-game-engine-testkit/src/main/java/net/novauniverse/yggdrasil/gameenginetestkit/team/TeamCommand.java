package net.novauniverse.yggdrasil.gameenginetestkit.team;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionDefault;

import java.util.List;
import java.util.UUID;

/** Test-kit commands for joining, leaving, and listing teams. */
@Command(
        value = "team",
        description = "Manage test-kit teams",
        permission = "yggdrasil.sdk.team",
        permissionDescription = "Allows use of the GameEngineTestKit team commands",
        permissionDefault = PermissionDefault.OP
)
public final class TeamCommand {
    private static final Component USAGE_JOIN = Component.text("Usage: /team join <number> [player]", NamedTextColor.YELLOW);
    private static final Component USAGE_LEAVE = Component.text("Usage: /team leave [player]", NamedTextColor.YELLOW);
    private static final Component PLAYER_REQUIRED = Component.text("Specify a player when using this command from console.", NamedTextColor.RED);

    /** Creates the team command handler. */
    public TeamCommand() {
    }

    /** Adds a player to a numbered team, optionally targeting another online player. */
    @Subcommand("join")
    public void join(CommandSender sender, String[] args) {
        TeamManager manager = getEnabledTeamManager(sender);
        if (manager == null) {
            return;
        }
        if (args.length < 1 || args.length > 2) {
            sender.sendMessage(USAGE_JOIN);
            return;
        }

        int teamNumber;
        try {
            teamNumber = Integer.parseInt(args[0]);
        } catch (NumberFormatException exception) {
            sender.sendMessage(Component.text("Team number must be a number.", NamedTextColor.RED));
            return;
        }
        List<AbstractTeam> teams = manager.getTeams();
        if (teamNumber < 1 || teamNumber > teams.size()) {
            sender.sendMessage(Component.text("No team exists with number " + teamNumber + ".", NamedTextColor.RED));
            return;
        }

        Player target = resolveTarget(sender, args, 1);
        if (target == null) {
            return;
        }
        AbstractTeam team = teams.get(teamNumber - 1);
        teams.forEach(existingTeam -> existingTeam.getMembers().remove(target.getUniqueId()));
        team.getMembers().add(target.getUniqueId());

        target.sendMessage(Component.text("You joined ", NamedTextColor.GREEN)
                .append(Component.text(team.getDisplayName(), team.getTextColor())));
        if (sender != target) {
            sender.sendMessage(Component.text("Added " + target.getName() + " to ", NamedTextColor.GREEN)
                    .append(Component.text(team.getDisplayName(), team.getTextColor())));
        }
    }

    /** Removes a player from their current team, optionally targeting another online player. */
    @Subcommand("leave")
    public void leave(CommandSender sender, String[] args) {
        TeamManager manager = getEnabledTeamManager(sender);
        if (manager == null) {
            return;
        }
        if (args.length > 1) {
            sender.sendMessage(USAGE_LEAVE);
            return;
        }

        Player target = resolveTarget(sender, args, 0);
        if (target == null) {
            return;
        }
        AbstractTeam team = manager.getPlayerTeam(target);
        if (team == null) {
            Component message = Component.text(target == sender ? "You are not on a team." : target.getName() + " is not on a team.",
                    NamedTextColor.YELLOW);
            sender.sendMessage(message);
            return;
        }

        team.getMembers().remove(target.getUniqueId());
        target.sendMessage(Component.text("You left ", NamedTextColor.YELLOW)
                .append(Component.text(team.getDisplayName(), team.getTextColor())));
        if (sender != target) {
            sender.sendMessage(Component.text("Removed " + target.getName() + " from ", NamedTextColor.YELLOW)
                    .append(Component.text(team.getDisplayName(), team.getTextColor())));
        }
    }

    /** Lists teams and their members. */
    @Subcommand("list")
    public void list(CommandSender sender, String[] args) {
        TeamManager manager = getEnabledTeamManager(sender);
        if (manager == null) {
            return;
        }
        if (args.length != 0) {
            sender.sendMessage(Component.text("Usage: /team list", NamedTextColor.YELLOW));
            return;
        }

        List<AbstractTeam> teams = manager.getTeams();
        sender.sendMessage(Component.text("Teams (" + teams.size() + ")", NamedTextColor.GOLD));
        for (AbstractTeam team : teams) {
            Component line = Component.text("• ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(team.getDisplayName(), team.getTextColor()))
                    .append(Component.text(" [" + team.size() + "]: ", NamedTextColor.GRAY));
            if (team.getMembers().isEmpty()) {
                line = line.append(Component.text("No members", NamedTextColor.DARK_GRAY));
            } else {
                Component memberList = Component.empty();
                boolean first = true;
                for (UUID memberId : team.getMembers()) {
                    OfflinePlayer member = Bukkit.getOfflinePlayer(memberId);
                    String name = member.getName() == null ? memberId.toString() : member.getName();
                    if (!first) {
                        memberList = memberList.append(Component.text(", ", NamedTextColor.DARK_GRAY));
                    }
                    memberList = memberList.append(Component.text(name, team.getTextColor()));
                    first = false;
                }
                line = line.append(memberList);
            }
            sender.sendMessage(line);
        }
    }

    /** Suggests team numbers for join commands. */
    @TabComplete(value = "join", argument = 0)
    public List<String> completeTeamNumber(CommandSender sender, String[] args) {
        TeamManager manager = enabledTeamManager();
        if (manager == null) {
            return List.of();
        }
        return java.util.stream.IntStream.rangeClosed(1, manager.getTeams().size())
                .mapToObj(Integer::toString)
                .toList();
    }

    /** Suggests online player names for join and leave commands. */
    @TabComplete(value = "join", argument = 1)
    @TabComplete(value = "leave", argument = 0)
    public List<String> completePlayerName(CommandSender sender, String[] args) {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }

    private TeamManager getEnabledTeamManager(CommandSender sender) {
        TeamManager manager = enabledTeamManager();
        if (manager == null) {
            sender.sendMessage(Component.text("Teams disabled", NamedTextColor.RED));
        }
        return manager;
    }

    private TeamManager enabledTeamManager() {
        Yggdrasil yggdrasil = Yggdrasil.getInstance();
        if (yggdrasil == null || !yggdrasil.getModuleManager().isEnabled(TeamManager.class)) {
            return null;
        }
        return yggdrasil.getModuleManager().getModule(TeamManager.class);
    }

    private Player resolveTarget(CommandSender sender, String[] args, int targetArgument) {
        if (args.length <= targetArgument) {
            if (sender instanceof Player player) {
                return player;
            }
            sender.sendMessage(PLAYER_REQUIRED);
            return null;
        }
        Player target = Bukkit.getPlayerExact(args[targetArgument]);
        if (target == null) {
            sender.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
        }
        return target;
    }
}


