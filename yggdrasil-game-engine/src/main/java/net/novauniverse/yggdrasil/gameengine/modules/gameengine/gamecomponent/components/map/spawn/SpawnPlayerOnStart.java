package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.spawn;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule;
import net.novauniverse.yggdrasil.module.ModuleManager;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.World;

/**
 * Game component that spawns players at the start of the game. Required map module is {@link net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule} to be provided
 */
public class SpawnPlayerOnStart extends GameComponent {
    /** Creates the spawn component for the specified game. */
    public SpawnPlayerOnStart(Game game) {
        super(game);
    }

    /** Spawns participating players at the configured map spawn locations when the game starts. */
    @Override
    public void onStart() {
        GameMap map = getGame().getGameComponent(GameMap.class);
        SpawnLocationMapModule spawnLocations = map.getMapModule(SpawnLocationMapModule.class);
        World world = map.getWorld();

        if(spawnLocations.getSpawnLocations().isEmpty()) {
            throw new IllegalStateException("No spawn locations provided in map " + map.getMapData().name() + ". Please provide at least one spawn location in the map configuration.");
        }

        if(getGame().isUsingTeams() && Yggdrasil.getInstance().getModuleManager().isEnabled(TeamManager.class)) {


        } else {

        }
    }
}
