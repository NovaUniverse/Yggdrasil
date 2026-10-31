package net.novauniverse.yggdrasil.gameengine.modules.gameengine;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.GracePeriodMapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnCagesMapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpectatorLocationMapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.MapRepository;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker.MapPicker;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker.RandomMapPicker;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.populator.GamePopulator;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Module responsible for tracking the currently loaded game. */
public class GameManager extends YggdrasilModule implements Listener {
    private MapRepository mapRepository;
    private MapPicker mapPicker;
    private GamePopulator populator = null;
    private Game game;
    private final Map<String, RegisteredMapModule> mapModuleTypes = new LinkedHashMap<>();

    /** Creates the game-engine module. */
    public GameManager() {
        super("game_engine");
        this.mapRepository = new MapRepository();
        this.mapPicker = new RandomMapPicker();
    }

    /**
     * Returns the currently loaded game, or {@code null} if none has been loaded.
     *
     * @return current game, or {@code null}
     */
    public Game getGame() {
        return game;
    }

    /** Registers the built-in map modules when this module is loaded. */
    @Override
    public void onLoad() {
        this.registerMapModule(YggdrasilGameEngine.getInstance(), "yggdrasil.spawn_locations", SpawnLocationMapModule.class);
        this.registerMapModule(YggdrasilGameEngine.getInstance(), "yggdrasil.spectator_location", SpectatorLocationMapModule.class);
        this.registerMapModule(YggdrasilGameEngine.getInstance(), "yggdrasil.grace_period", GracePeriodMapModule.class);
        this.registerMapModule(YggdrasilGameEngine.getInstance(), "yggdrasil.spawn_cages", SpawnCagesMapModule.class);
    }

    /**
     * Assigns and loads the game managed by this module.
     *
     * @param game game to load
     */
    public void loadGame(Game game) {
        this.game = game;
        this.game.load();
    }

    /**
     * Returns the optional player populator used when a game starts.
     *
     * @return current populator, or {@code null} if automatic population is not configured
     */
    public GamePopulator getPopulator() {
        return populator;
    }

    /**
     * Sets the optional player populator used when a game starts.
     *
     * @param populator populator to use, or {@code null} to disable automatic population
     */
    public void setPopulator(GamePopulator populator) {
        this.populator = populator;
    }

    /**
     * Returns the repository containing the available map definitions.
     *
     * @return current map repository
     */
    public MapRepository getMapRepository() {
        return mapRepository;
    }

    /**
     * Sets the strategy used to choose a map for a game.
     *
     * @param mapPicker map selection strategy
     */
    public void setMapPicker(MapPicker mapPicker) {
        this.mapPicker = mapPicker;
    }

    /**
     * Returns the current map-selection strategy.
     *
     * @return current map picker
     */
    public MapPicker getMapPicker() {
        return mapPicker;
    }

    /**
     * Registers a map-module implementation under its JSON configuration key.
     * Implementations must expose a public constructor accepting {@link Game} and {@link JsonObject}.
     *
     * @param name module key used under the map definition's {@code modules} object
     * @param moduleType implementation class
     * @throws IllegalArgumentException if the name is blank, the constructor is missing, or the key is registered already
     */
    public void registerMapModule(String name, Class<? extends MapModule> moduleType) {
        registerMapModule(getPlugin(), name, moduleType);
    }

    /**
     * Registers a map-module implementation under its JSON configuration key and associates it with an owner.
     *
     * @param owner plugin whose disable lifecycle removes the registration
     * @param name module key used under the map definition's {@code modules} object
     * @param moduleType implementation class with the required public constructor
     */
    public void registerMapModule(Plugin owner, String name, Class<? extends MapModule> moduleType) {
        String key = normalizeMapModuleName(name);
        Plugin plugin = Objects.requireNonNull(owner, "owner");
        if (!plugin.isEnabled()) {
            throw new IllegalArgumentException("Map module owner plugin must be enabled: " + plugin.getName());
        }
        Class<? extends MapModule> type = Objects.requireNonNull(moduleType, "moduleType");
        try {
            type.getConstructor(Game.class, JsonObject.class);
        } catch (NoSuchMethodException exception) {
            throw new IllegalArgumentException("Map module " + type.getName()
                    + " must have a public constructor accepting (Game, JsonObject).", exception);
        }
        if (mapModuleTypes.putIfAbsent(key, new RegisteredMapModule(plugin, type)) != null) {
            throw new IllegalArgumentException("A map module is already registered with name '" + key + "'.");
        }
    }

    /**
     * Returns the module class registered for a map configuration key.
     *
     * @param name registered key, with or without a namespace
     * @return registered module implementation class
     */
    public Class<? extends MapModule> getRegisteredMapModule(String name) {
        String key = normalizeMapModuleName(name);
        return requireRegisteredMapModule(key).type();
    }

    /**
     * Returns the plugin that registered the map-module name.
     *
     * @param name registered key, with or without a namespace
     * @return owning plugin
     */
    public Plugin getRegisteredMapModuleOwner(String name) {
        return requireRegisteredMapModule(normalizeMapModuleName(name)).owner();
    }

    /**
     * Starts the loaded game if it is ready and has not already started.
     *
     * @return {@code true} if the game started successfully
     */
    public boolean startGame() {
        if (this.game == null || !this.game.isLoaded()) {
            return false;
        }

        if (this.game.hasStarted()) {
            return false;
        }

        this.game.start();
        return this.game.hasStarted();
    }

    /**
     * Removes map-module registrations and active instances owned by a plugin as it disables.
     *
     * @param event plugin-disable event
     */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        Plugin disabledPlugin = event.getPlugin();
        List<String> removedNames = mapModuleTypes.entrySet().stream()
                .filter(entry -> entry.getValue().owner() == disabledPlugin)
                .map(Map.Entry::getKey)
                .toList();
        removedNames.forEach(mapModuleTypes::remove);

        if (!removedNames.isEmpty() && game != null) {
            GameMap gameMap = game.getGameComponent(GameMap.class);
            if (gameMap != null) {
                gameMap.unregisterModulesOwnedBy(disabledPlugin);
            }
        }
    }

    /**
     * Allows setting a custom map repository with custom behavior.
     * @param mapRepository The map repository to use for managing game maps.
     */
    public void setMapRepository(MapRepository mapRepository) {
        this.mapRepository = mapRepository;
    }

    private static String normalizeMapModuleName(String name) {
        String key = Objects.requireNonNull(name, "name").trim();
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Map module name cannot be blank.");
        }
        return key.toLowerCase(Locale.ROOT);
    }

    private RegisteredMapModule requireRegisteredMapModule(String key) {
        RegisteredMapModule registration = mapModuleTypes.get(key);
        if (registration == null) {
            throw new IllegalArgumentException("No map module is registered with name '" + key + "'.");
        }
        return registration;
    }

    private record RegisteredMapModule(Plugin owner, Class<? extends MapModule> type) {
    }
}
