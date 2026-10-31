package net.novauniverse.yggdrasil.gameenginetestkit.team;

import net.kyori.adventure.text.Component;
import net.novauniverse.yggdrasil.gameenginetestkit.GameEngineTestKit;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeamProvider;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Supplies numbered color-coded teams for the GameEngineTestKit. */
public class TestTeamProvider extends AbstractTeamProvider {
    private final List<AbstractTeam> teams;
    private final int size;

    /**
     * Creates the requested number of test teams.
     *
     * @param size number of teams to create
     */
    public TestTeamProvider(int size) {
        this.size = size;
        teams = new ArrayList<>();
        for(int i = 0; i < size; i++) {
            TeamColorMapper.TeamColor color = TeamColorMapper.forTeamIndex(i);
            GameEngineTestKit.getInstance().getYLogger().info("Register team " + (i + 1) + " with dye color " + color.dyeColor());
            teams.add(new TestTeam(i + 1, color.dyeColor(), color.textColor()));
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<AbstractTeam> getTeams() {
        return teams;
    }

    /**
     * Moves a player into the specified team, removing them from other teams first.
     *
     * @param team destination team
     * @param player player to move
     */
    public void joinTeam(AbstractTeam team, Player player) {
        for(AbstractTeam t : teams) {
            if (t.getMembers().contains(player.getUniqueId())) {
                t.getMembers().remove(player.getUniqueId());
                GameEngineTestKit.getInstance().getYLogger().info("Removed player " + player.getName() + " from team " + t.getDisplayName());
            }
        }
        team.getMembers().add(player.getUniqueId());
        GameEngineTestKit.getInstance().getYLogger().info("Player " + player.getName() + " joined team " + team.getDisplayName());
        player.sendMessage(Component.text("You have joined team ")
                .append(Component.text(team.getDisplayName(), team.getTextColor())));
    }

    /**
     * Removes a player from their current team, if they belong to one.
     *
     * @param player player to remove
     */
    public void leaveTeam(Player player) {
        for(AbstractTeam t : teams) {
            if (t.getMembers().contains(player.getUniqueId())) {
                t.getMembers().remove(player.getUniqueId());
                GameEngineTestKit.getInstance().getYLogger().info("Player " + player.getName() + " left team " + t.getDisplayName());
                player.sendMessage(Component.text("You have left team ")
                        .append(Component.text(t.getDisplayName(), t.getTextColor())));
                return;
            }
        }
        GameEngineTestKit.getInstance().getYLogger().info("Player " + player.getName() + " is not in any team");
    }
}
