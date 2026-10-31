package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.elimination;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.UUID;

/**
 * Game component that eliminates players from the game when they die.
 */
public class EliminatePlayerOnDeath extends GameComponent implements Listener {
    /**
     * Creates the death-elimination component for the specified game.
     *
     * @param game game monitored by this component
     */
    public EliminatePlayerOnDeath(Game game) {
        super(game);
    }

    /**
     * Removes a game participant when they die and records their killer, if present.
     *
     * @param event player-death event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if(getGame().isPlayerInGame(player)) {
            UUID killer = null;
            if(player.getKiller() != null) {
                killer = player.getKiller().getUniqueId();
            }
            getGame().getGameEngineLogger().debug("Removing player " + player.getName() + " from game due to death. Killer: " + (killer != null ? killer : "none"));
            getGame().removePlayer(player.getUniqueId(), killer);
        }

    }
}
