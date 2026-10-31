package net.novauniverse.yggdrasil.gameengine.modules.gameengine.populator;

import org.bukkit.entity.Player;

import java.util.List;

/**
 * GamePopulator is responsible for populating a game with players. It is called when the game starts and should return a list of players that should be added to the game.
 *
 * Players can also manually be added by calling the addPlayer function in game directly
 */
public interface GamePopulator {
    /**
     * Get a list of players that should be added to the game This is automatically called when game starts before any callbacks run.
     * @return List of players to add to the game
     */
    List<Player> populate();
}
