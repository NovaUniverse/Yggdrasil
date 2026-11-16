package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Game components are modular behaviors that can be added to games.
 * They are registered by calling {@link Game#addGameComponent(Class)} in the game constructor and are automatically loaded, started, and ended with the game.
 * A component can also implement {@link org.bukkit.event.Listener} and will then also have their listeners automatically registered when game starts and unregister when game ends.
 */
public abstract class GameComponent {
    private final Game game;
    private final List<Class<? extends YggdrasilModule>> requiredModules = new ArrayList<>();

    /**
     * Creates a component associated with the specified game.
     *
     * @param game game that owns this component
     */
    public GameComponent(Game game) {
        this.game = game;
    }

    /**
     * Returns the game that owns this component.
     *
     * @return the owning game
     */
    public Game getGame() {
        return game;
    }

    /**
     * Returns the plugin associated with this component's game.
     *
     * @return the owning plugin
     */
    public Plugin getPlugin() {
        return game.getPlugin();
    }

    /**
     * Called when game is loaded. This is called before the onLoad() method of the game itself, so components can be used to set up the game before it is loaded.
     */
    public void onLoad() {}

    /**
     * Called when game is about to start. This is called before the onStart() method of the game itself, so components can be used to set up the game before it is started.
     */
    public void preStart() {}

    /**
     * Called while the game is starting, after {@link #preStart()} and before the owning game's {@link Game#onStart()} hook.
     */
    public void onStart() {}

    /**
     * Called while the game is ending, after this component's listeners are unregistered and before the owning game's {@link Game#onEnd(String)} hook.
     * @param reason explanation for ending the game
     */
    public void onEnd(String reason) {}

    /**
     * Called when this component is removed by the game debug command, after its Bukkit listeners are unregistered.
     * Override this to stop tasks or release resources before the component is detached from its game.
     */
    public void onDebugUnload() {}

    /**
     * Called when a player is added to the game. This is called after player gets added to the player array.
     * @param uuid The {@link UUID} of the player that was added to the game.
     */
    public void onPlayerAdded(UUID uuid) {}

    /**
     * Called when a player is removed from the game. This is called after player gets removed from the player array.
     * @param uuid The {@link UUID} of the player that was removed from the game.
     */
    public void onPlayerRemoved(UUID uuid) {}

    /**
     * Declares a Yggdrasil module that must be enabled when this component loads.
     *
     * @param moduleClass module type required by this component
     */
    protected void addModuleRequirement(Class<? extends YggdrasilModule> moduleClass) {
        requiredModules.add(moduleClass);
    }

    /**
     * Returns an immutable snapshot of the modules required by this component.
     *
     * @return required module types
     */
    public List<Class<? extends YggdrasilModule>> getRequiredModules() {
        return List.copyOf(requiredModules);
    }
}
