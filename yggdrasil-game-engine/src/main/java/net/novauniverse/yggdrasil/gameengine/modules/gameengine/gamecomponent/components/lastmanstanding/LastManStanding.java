package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.lastmanstanding;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner.PlayerWinner;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.winner.TeamWinner;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import net.novauniverse.yggdrasil.task.Task;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A game component that ends the game when only one player or team is left in the game and sets the winner.
 */
public class LastManStanding extends GameComponent {
    private final Task checkTask;

    /**
     * Creates a component that periodically checks for a remaining player or team.
     *
     * @param game game monitored by this component
     */
    public LastManStanding(Game game) {
        super(game);
        this.checkTask = new Task(this.getPlugin(), this::runCheck, 20L);
    }

    /**
     * Rechecks whether a winner remains after a player leaves the game.
     * @param uuid UUID of the removed player
     */
    @Override
    public void onPlayerRemoved(UUID uuid) {
        this.runCheck();
    }

    /** Starts periodic checks for a remaining player or team. */
    @Override
    public void onStart() {
        checkTask.start();
    }

    /**
     * Stops periodic winner checks when the game ends.
     * @param reason explanation for ending the game
     */
    @Override
    public void onEnd(String reason) {
        checkTask.stop();
    }

    @Override
    public void onDebugUnload() {
        checkTask.stop();
    }

    /**
     * Checks the current game participants and ends the game if none or one eligible
     * winner remains. When team play is enabled and the team manager is available,
     * unteamed players and distinct teams are considered separately.
     */
    public void runCheck() {
        if (!getGame().isRunning()) {
            return;
        }
        TeamManager teamManager = null;
        if (getGame().isUsingTeams() && Yggdrasil.getInstance().getModuleManager().isEnabled(TeamManager.class)) {
            teamManager = Yggdrasil.getInstance().getModuleManager().getModule(TeamManager.class);
        }

        List<UUID> players = getGame().getPlayers();


        if (teamManager == null) {
            // Easy check, just check if array is empty or has one entry
            if (players.isEmpty()) {
                getGame().end("No players left in the game.");
            } else if (players.size() == 1) {
                getGame().setWinner(new PlayerWinner(players.getFirst()));
                getGame().end("Only one player left in the game.");
            }
        } else {
            List<UUID> soloPlayers = new ArrayList<>();
            List<AbstractTeam> teams = new ArrayList<>();

            for (UUID player : players) {
                AbstractTeam team = teamManager.getPlayerTeam(player);
                if (team == null) {
                    soloPlayers.add(player);
                } else if (!teams.contains(team)) {
                    teams.add(team);
                }
            }

            if (soloPlayers.isEmpty() && teams.isEmpty()) {
                getGame().end("No players or teams left in the game.");
            } else if (soloPlayers.size() == 1 && teams.isEmpty()) {
                getGame().setWinner(new PlayerWinner(soloPlayers.getFirst()));
                getGame().end("Only one player left in the game.");
            } else if (soloPlayers.isEmpty() && teams.size() == 1) {
                getGame().setWinner(new TeamWinner(teams.getFirst()));
                getGame().end("Only one team left in the game.");
            }
        }
    }
}
}
