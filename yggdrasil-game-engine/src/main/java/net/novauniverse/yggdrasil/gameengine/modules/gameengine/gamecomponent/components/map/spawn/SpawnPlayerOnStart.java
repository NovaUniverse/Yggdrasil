package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.spawn;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule.ConfiguredSpawnLocation;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import net.novauniverse.yggdrasil.task.DelayedRunner;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Game component that spawns players at the start of the game. Required map module is {@link net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules.SpawnLocationMapModule} to be provided
 */
public class SpawnPlayerOnStart extends GameComponent {
    /**
     * Creates the spawn component for the specified game.
     *
     * @param game game whose participants will be teleported
     */
    public SpawnPlayerOnStart(Game game) {
        super(game);
    }

    /** Spawns participating players at the configured map spawn locations when the game starts. */
    @Override
    public void onStart() {
        GameMap map = getGame().getGameComponent(GameMap.class);
        SpawnLocationMapModule spawnLocations = map.getMapModule(SpawnLocationMapModule.class);
        World world = map.getWorld();
        assert spawnLocations != null;
        boolean onePerTeam = spawnLocations.isOnePerTeam();

        if(spawnLocations.getSpawnLocations().isEmpty()) {
            assert map.getMapData() != null;
            throw new IllegalStateException("No spawn locations provided in map " + map.getMapData().name() + ". Please provide at least one spawn location in the map configuration.");
        }

        List<SpawnGroup> spawnGroups = new ArrayList<>();
        if(getGame().isUsingTeams() && Yggdrasil.getInstance().getModuleManager().isEnabled(TeamManager.class)) {
            TeamManager teamManager = Yggdrasil.getInstance().getModuleManager().getModule(TeamManager.class);
            // First we find all teams with players
            assert teamManager != null;
            teamManager.getTeams().stream().filter(AbstractTeam::hasOnlineMembers).forEach(team -> {
                // Now find all online players in the team that are in the game
                List<Player> players = team.getOnlinePlayers().stream().filter(p -> getGame().isPlayerInGame(p)).toList();
                if(!players.isEmpty()) {
                    // Add the team and its players to the spawn groups
                    spawnGroups.add(new SpawnGroup(players, team.getDyeColor()));
                }
            });

            // Finally scan for non-team players that are in game and add them to the spawn groups
            Bukkit.getOnlinePlayers().stream().filter(p -> getGame().isPlayerInGame(p) && teamManager.getPlayerTeam(p) == null).forEach(player -> {
                spawnGroups.add(new SpawnGroup(List.of(player), null));
            });
        } else {
            Bukkit.getOnlinePlayers().stream().filter(p -> getGame().isPlayerInGame(p)).forEach(player -> {
                // One player per group, no team color
                spawnGroups.add(new SpawnGroup(List.of(player), null));
            });
        }

        List<ConfiguredSpawnLocation> availableLocations = new ArrayList<>();
        spawnGroups.stream()
                // Allocate groups with a configured color match before fallback groups can use those locations.
                .sorted(Comparator.comparing((SpawnGroup group) -> hasConfiguredColorMatch(group, spawnLocations)).reversed())
                .forEach(group -> {
                    if(onePerTeam) {
                        Location location = takeSpawnLocation(group, spawnLocations, availableLocations).location().centered().apply(world);
                        group.players().forEach(player -> {
                            player.teleport(location);
                            doDelayedTeleport(player, location);
                        });
                    } else {
                        group.players().forEach(player -> {
                            Location location = takeSpawnLocation(group, spawnLocations, availableLocations).location().centered().apply(world);
                            player.teleport(location);
                            doDelayedTeleport(player, location);
                        });
                    }
                });
    }

    /**
     * Does an additional delayed teleport after 10 tick to ensure player does not get stuck
     * @param player The player to teleport
     * @param location The location to teleport the player to
     */
    private void doDelayedTeleport(Player player, Location location) {
        DelayedRunner.run(getPlugin(), () -> {;
            if(player.isOnline()) {
                player.teleport(location);
            }
        }, 10L);
    }

    private boolean hasConfiguredColorMatch(SpawnGroup group, SpawnLocationMapModule spawnLocations) {
        return group.color() != null && spawnLocations.getSpawnLocations().stream()
                .anyMatch(location -> group.color().equals(location.color()));
    }

    private ConfiguredSpawnLocation takeSpawnLocation(SpawnGroup group, SpawnLocationMapModule spawnLocations, List<ConfiguredSpawnLocation> availableLocations) {
        if(availableLocations.isEmpty()) {
            spawnLocations.getSpawnLocations().forEach(location -> availableLocations.add(
                    new ConfiguredSpawnLocation(location.location().clone(), location.color())
            ));
        }

        ConfiguredSpawnLocation selected = null;
        if(group.color() != null) {
            selected = availableLocations.stream()
                    .filter(location -> group.color().equals(location.color()))
                    .findFirst()
                    .orElse(null);
        }
        if(selected == null) {
            selected = availableLocations.stream()
                    .filter(location -> location.color() != null)
                    .findFirst()
                    .orElse(availableLocations.getFirst());
        }
        availableLocations.remove(selected);
        return selected;
    }

    private record SpawnGroup(List<Player> players, @Nullable DyeColor color) {
    }
}

