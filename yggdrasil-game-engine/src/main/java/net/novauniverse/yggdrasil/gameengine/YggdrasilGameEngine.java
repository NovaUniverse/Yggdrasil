package net.novauniverse.yggdrasil.gameengine;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.CommandRegistration;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.GameLobby;
import net.novauniverse.yggdrasil.gameengine.commands.GameCommand;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import org.bukkit.plugin.java.JavaPlugin;

/** Plugin entry point that registers and manages the game-engine module. */
public final class YggdrasilGameEngine extends JavaPlugin {
    private static YggdrasilGameEngine instance;
    private YggdrasilLogger yggdrasilLogger;
    private CommandRegistration gameCommandRegistration;

    /** Creates the GameEngine plugin entry point. */
    public YggdrasilGameEngine() {
    }

    /**
     * Returns the currently enabled game-engine plugin instance, if available.
     *
     * @return plugin instance, or {@code null} if it is not enabled
     */
    public static YggdrasilGameEngine getInstance() {
        return instance;
    }

    /** Registers the game manager when this plugin is enabled. */
    @Override
    public void onEnable() {
        YggdrasilGameEngine.instance = this;
        this.yggdrasilLogger = Yggdrasil.getInstance().createLogger("GameEngine");
        Yggdrasil.getInstance().getModuleManager().registerModule(this, GameManager.class);
        Yggdrasil.getInstance().getModuleManager().registerModule(this, GameLobby.class);
        gameCommandRegistration = Yggdrasil.getInstance().registerCommands(this, new GameCommand());
    }

    /** Performs game-engine shutdown when this plugin is disabled. */
    @Override
    public void onDisable() {
        if (gameCommandRegistration != null) {
            gameCommandRegistration.close();
            gameCommandRegistration = null;
        }
        if (instance == this) {
            instance = null;
        }
    }

    /**
     * Returns the logger configured for the game-engine plugin.
     *
     * @return game-engine logger
     */
    public YggdrasilLogger getYggdrasilLogger() {
        return yggdrasilLogger;
    }
}

