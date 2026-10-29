package net.novauniverse.yggdrasil.gameengine;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import org.bukkit.plugin.java.JavaPlugin;

/** Plugin entry point that registers and manages the game-engine module. */
public final class YggdrasilGameEngine extends JavaPlugin {
    private static YggdrasilGameEngine instance;
    private YggdrasilLogger yggdrasilLogger;

    /** Returns the currently enabled game-engine plugin instance, if available. */
    public static YggdrasilGameEngine getInstance() {
        return instance;
    }

    /** Registers the game manager when this plugin is enabled. */
    @Override
    public void onEnable() {
        YggdrasilGameEngine.instance = this;
        this.yggdrasilLogger = Yggdrasil.getInstance().createLogger("GameEngine");
        Yggdrasil.getInstance().getModuleManager().registerModule(this, GameManager.class);
    }

    /** Performs game-engine shutdown when this plugin is disabled. */
    @Override
    public void onDisable() {
        // TODO: Shut down the Yggdrasil game engine.
    }

    /** Returns the logger configured for the game-engine plugin. */
    public YggdrasilLogger getYggdrasilLogger() {
        return yggdrasilLogger;
    }
}

