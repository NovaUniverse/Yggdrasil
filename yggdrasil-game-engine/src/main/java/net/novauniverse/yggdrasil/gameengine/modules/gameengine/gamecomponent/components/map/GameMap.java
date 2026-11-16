package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map;

import com.google.gson.JsonObject;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.module.modules.multiverse.ManagedWorld;
import net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Game component that selects a map, loads its world, and manages its configured map modules. */
public class GameMap extends GameComponent {
    private  @Nullable GameMapData mapData = null;
    private ManagedWorld managedWorld = null;
    private final List<LoadedMapModule> modules = new ArrayList<>();

    /**
     * Creates the map component for the specified game.
     *
     * @param game game that owns the component
     */
    public GameMap(Game game) {
        super(game);
        this.addModuleRequirement(MultiverseManager.class);
    }

    /** Selects and loads the map and instantiates its configured map modules before the game starts. */
    @Override
    public void preStart() {
        GameMapData data = getGame().getGameManager().getMapPicker().pickMap();
        if(data == null) {
            throw new IllegalStateException("No map was picked for the game. Ensure that there are maps available in the MapRepository and that the MapPicker is functioning correctly.");
        }
        // Ensure that world file exists as a file or folder
        if(!data.worldTemplateFile().exists()) {
            throw new IllegalStateException("The world template file for the picked map does not exist: " + data.worldTemplateFile().getAbsolutePath());
        }

        this.mapData = data;

        MultiverseManager multiverseManager = Yggdrasil.getInstance().getModuleManager().getModule(MultiverseManager.class);
        List<LoadedMapModule> configuredModules = createMapModules(data);
        this.getGame().getGameEngineLogger().info("Loading map: " + data.name() + " from template: " + data.worldTemplateFile().getAbsolutePath());
        this.managedWorld = multiverseManager.create(data.name())
                .fromTemplate(data.worldTemplateFile().toPath())
                .ownedBy(this.getPlugin())
                .withAutosave(false)
                .withRetention(MultiverseManager.Retention.TEMPORARY)
                .build();
        modules.clear();
        modules.addAll(configuredModules);
    }

    /** Forwards the game's start callback to each configured map module. */
    @Override
    public void onStart() {
        for (LoadedMapModule loaded : modules) {
            if (loaded.module() instanceof Listener listener) {
                Bukkit.getPluginManager().registerEvents(listener, loaded.owner());
            }
            loaded.module().onStart();
        }
    }

    /** Forwards the game's end callback to each configured map module. */
    @Override
    public void onEnd(String reason) {
        for (LoadedMapModule loaded : modules) {
            unregisterListener(loaded.module());
            loaded.module().onEnd(reason);
        }
    }

    /** Stops configured map modules and unregisters their listeners when this component is debug-unloaded. */
    @Override
    public void onDebugUnload() {
        RuntimeException cleanupFailure = null;
        for (LoadedMapModule loaded : List.copyOf(modules)) {
            unregisterListener(loaded.module());
            try {
                loaded.module().onEnd("debug unload");
            } catch (RuntimeException exception) {
                getGame().getGameEngineLogger().error("Map module " + loaded.module().getClass().getName()
                        + " failed to clean up during debug unload: " + exception.getMessage());
                if (cleanupFailure == null) {
                    cleanupFailure = exception;
                } else {
                    cleanupFailure.addSuppressed(exception);
                }
            }
        }
        modules.clear();
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }

    /** Notifies each configured map module after a player joins the game. */
    @Override
    public void onPlayerAdded(UUID uuid) {
        modules.forEach(loaded -> loaded.module().onPlayerAdded(uuid));
    }

    /** Notifies each configured map module after a player leaves the game. */
    @Override
    public void onPlayerRemoved(UUID uuid) {
        modules.forEach(loaded -> loaded.module().onPlayerRemoved(uuid));
    }

    /**
     * Returns the first module assignable to the requested type, or {@code null} if absent.
     *
     * @param <T> requested map-module type
     * @param moduleType class used to find the module
     * @return matching module, or {@code null} if the map has none
     */
    public <T extends MapModule> @Nullable T getMapModule(Class<T> moduleType) {
        Objects.requireNonNull(moduleType, "moduleType");
        for (LoadedMapModule loaded : modules) {
            MapModule module = loaded.module();
            if (moduleType.isInstance(module)) {
                return moduleType.cast(module);
            }
        }
        return null;
    }

    /**
     * Returns a map module as an optional value.
     *
     * @param <T> requested map-module type
     * @param moduleType class used to find the module
     * @return matching module, or an empty optional if the map has none
     */
    public <T extends MapModule> java.util.Optional<T> getMapModuleOptional(Class<T> moduleType) {
        return java.util.Optional.ofNullable(getMapModule(moduleType));
    }


    /**
     * Returns an immutable snapshot of the map modules instantiated for the selected map.
     *
     * @return configured map modules
     */
    public List<MapModule> getModules() {
        return modules.stream().map(LoadedMapModule::module).toList();
    }

    /**
     * Cleans up and removes only the map-module instances registered by the disabled plugin.
     *
     * @param owner plugin whose map-module instances should be removed
     */
    public void unregisterModulesOwnedBy(Plugin owner) {
        Objects.requireNonNull(owner, "owner");
        for (LoadedMapModule loaded : List.copyOf(modules)) {
            if (loaded.owner() != owner) {
                continue;
            }
            try {
                unregisterListener(loaded.module());
                loaded.module().onDisable();
            } catch (RuntimeException exception) {
                getGame().getGameEngineLogger().error("Map module " + loaded.module().getClass().getName()
                        + " failed to clean up while " + owner.getName() + " was disabling: "
                        + exception.getMessage());
            } finally {
                modules.remove(loaded);
            }
        }
    }

    /**
     * Returns the managed-world handle after a map has been loaded, or {@code null} before then.
     *
     * @return managed world, or {@code null} before loading
     */
    public @Nullable ManagedWorld getManagedWorld() {
        return managedWorld;
    }

    /**
     * Returns the selected map's data, or {@code null} before a map has been selected.
     *
     * @return selected map data, or {@code null}
     */
    public @Nullable GameMapData getMapData() {
        return mapData;
    }

    /**
     * Returns the selected map's loaded Bukkit world, or {@code null} if it is not available.
     *
     * @return loaded world, or {@code null}
     */
    public @Nullable World getWorld() {
        return managedWorld != null ? managedWorld.getWorld().orElse(null) : null;
    }

    private List<LoadedMapModule> createMapModules(GameMapData data) {
        GameManager gameManager = getGame().getGameManager();
        Map<String, JsonObject> configurations = data.modules();
        Map<String, Class<? extends MapModule>> registeredTypes = new LinkedHashMap<>();
        for (String moduleName : configurations.keySet()) {
            registeredTypes.put(moduleName, gameManager.getRegisteredMapModule(moduleName));
        }

        List<LoadedMapModule> createdModules = new ArrayList<>(configurations.size());
        for (Map.Entry<String, JsonObject> entry : configurations.entrySet()) {
            Class<? extends MapModule> moduleType = registeredTypes.get(entry.getKey());
            try {
                MapModule instance = moduleType.getConstructor(Game.class, JsonObject.class)
                        .newInstance(getGame(), entry.getValue());
                Plugin owner = gameManager.getRegisteredMapModuleOwner(entry.getKey());
                createdModules.add(new LoadedMapModule(owner, instance));
            } catch (InvocationTargetException exception) {
                Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                throw new IllegalStateException("Map module '" + entry.getKey() + "' failed to initialize.", cause);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not instantiate map module '" + entry.getKey() + "'.", exception);
            }
        }
        return createdModules;
    }

    private static void unregisterListener(MapModule module) {
        if (module instanceof Listener listener) {
            HandlerList.unregisterAll(listener);
        }
    }

    private record LoadedMapModule(Plugin owner, MapModule module) {
    }
}
