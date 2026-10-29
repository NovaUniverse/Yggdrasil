package net.novauniverse.yggdrasil.gameengine.modules.gameengine;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.event.Listener;

/** Module responsible for tracking the currently loaded game. */
public class GameManager extends YggdrasilModule implements Listener {
    private Game game;

    /** Creates the game-engine module. */
    public GameManager() {
        super("game_engine");
    }

    /** Returns the currently loaded game, or {@code null} if none has been loaded. */
    public Game getGame() {
        return game;
    }

    /** Assigns the game managed by this module. */
    public void loadGame(Game game) {
        this.game = game;
        this.game.load();
    }
}
