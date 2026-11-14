package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.task.Timer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds temporary barrier cages around configured spawn areas and opens them after a countdown.
 * Requires {@link SpawnLocationMapModule} to provide at least one spawn and its interior size.
 */
public class SpawnCagesMapModule extends MapModule implements Listener {
    private static final Sound COUNTDOWN_SOUND = Sound.sound(
            Key.key("block.note_block.pling"), Sound.Source.BLOCK, 1.0F, 1.0F);
    private static final Sound GO_SOUND = Sound.sound(
            Key.key("block.note_block.pling"), Sound.Source.BLOCK, 1.0F, 1.8F);
    private final int countdown;
    private final Timer timer;
    private final Map<BlockPosition, BlockData> originalBlocks = new LinkedHashMap<>();
    private boolean active = false;

    /**
     * Creates the module from its map configuration.
     *
     * @param game game that owns the module
     * @param configuration module configuration containing {@code countdown_seconds}
     * @throws IllegalArgumentException if the countdown is missing, invalid, or not positive
     */
    public SpawnCagesMapModule(Game game, JsonObject configuration) {
        super(game, configuration);
        if(!configuration.has("countdown_seconds") || !configuration.get("countdown_seconds").isJsonPrimitive() || !configuration.get("countdown_seconds").getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("SpawnCages module requires a 'countdown_seconds' number in its configuration.");
        }
        this.countdown = configuration.get("countdown_seconds").getAsInt();
        if (countdown <= 0) {
            throw new IllegalArgumentException("SpawnCages module requires 'countdown_seconds' to be a positive integer.");
        }

        timer = new Timer(this.getGame().getPlugin(), 1000L * countdown, TimeMode.Milliseconds);
        timer.addRepeatingHook(1000L, () -> {
            int secondsLeft = (int) Math.floor((double) timer.getTimeLeft() / 1000L);
            if (secondsLeft >= 0) {
                showCountdown(secondsLeft + 1);
                playSound(COUNTDOWN_SOUND);
            }
        });
        timer.setCallback(() -> {
            playSound(GO_SOUND);
            showTitle(Component.text("GO!", NamedTextColor.GREEN).decorate(TextDecoration.BOLD),
                    Component.empty(), Duration.ofSeconds(1));
            setCageState(false);
        });
    }

    private void setCageState(boolean state) {
        active = state;
        if (!state) {
            restoreOriginalBlocks();
            return;
        }

        GameMap map = getGame().getGameComponent(GameMap.class);
        if (map == null) {
            YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(
                    this.getClass().getName() + " could not find the GameMap component. Cannot create spawn cages.");
            return;
        }
        SpawnLocationMapModule spawnLocations = map.getMapModule(SpawnLocationMapModule.class);
        World world = map.getWorld();
        if (spawnLocations == null) {
            YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(this.getClass().getName()
                    + " could not find module " + SpawnLocationMapModule.class.getName()
                    + " in the map modules. Cannot create spawn cages.");
            return;
        }
        if (world == null) {
            YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(
                    this.getClass().getName() + " could not find the map world. Cannot create spawn cages.");
            return;
        }

        int size = spawnLocations.getSize();
        if (size < 1) {
            YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(
                    "Spawn location size must be positive to create spawn cages.");
            return;
        }
        int firstOffset = -(size / 2);
        int lastOffset = firstOffset + size - 1;
        spawnLocations.getSpawnLocations().forEach(spawnLocation -> {
            Location center = spawnLocation.location().apply(world);
            int centerX = center.getBlockX();
            int centerY = center.getBlockY();
            int centerZ = center.getBlockZ();
            if (centerY < world.getMinHeight() || centerY + 3 >= world.getMaxHeight()) {
                YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(
                        "Spawn cage at " + center + " exceeds the world's build height and was skipped.");
                return;
            }

            int firstX = centerX + firstOffset;
            int lastX = centerX + lastOffset;
            int firstZ = centerZ + firstOffset;
            int lastZ = centerZ + lastOffset;

            // Build three-block-high walls, leaving each corner open as shown in the cage layout.
            for (int height = 0; height < 3; height++) {
                int y = centerY + height;
                for (int x = firstX; x <= lastX; x++) {
                    setBarrier(world, x, y, firstZ - 1);
                    setBarrier(world, x, y, lastZ + 1);
                }
                for (int z = firstZ; z <= lastZ; z++) {
                    setBarrier(world, firstX - 1, y, z);
                    setBarrier(world, lastX + 1, y, z);
                }
            }

            // Cap the cage with a barrier roof the same width as the spawn area.
            int roofY = centerY + 3;
            for (int x = firstX; x <= lastX; x++) {
                for (int z = firstZ; z <= lastZ; z++) {
                    setBarrier(world, x, roofY, z);
                }
            }
        });
    }

    private void setBarrier(World world, int x, int y, int z) {
        Block block = world.getBlockAt(x, y, z);
        BlockPosition position = new BlockPosition(world, x, y, z);
        originalBlocks.putIfAbsent(position, block.getBlockData().clone());
        block.setType(Material.BARRIER, false);
    }

    private void restoreOriginalBlocks() {
        originalBlocks.forEach((position, blockData) ->
                position.world().getBlockAt(position.x(), position.y(), position.z()).setBlockData(blockData, false));
        originalBlocks.clear();
    }

    private void showCountdown(int secondsLeft) {
        Component subtitle = Component.text(secondsLeft, countdownTitleColor(secondsLeft))
                .decorate(TextDecoration.BOLD);
        showTitle(Component.empty(), subtitle, Duration.ofSeconds(1));
    }

    private static void showTitle(Component title, Component subtitle, Duration duration) {
        Title message = Title.title(title, subtitle,
                Title.Times.times(Duration.ZERO, duration, Duration.ZERO));
        Bukkit.getOnlinePlayers().forEach(player -> player.showTitle(message));
    }

    private static void playSound(Sound sound) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(sound);
        }
    }

    private TextColor countdownTitleColor(int secondsLeft) {
        float progress = Math.clamp(secondsLeft / (float) countdown, 0.0F, 1.0F);
        int red = Math.round(255.0F * (1.0F - progress));
        int green = Math.round(255.0F * progress);
        return TextColor.color(red, green, 0);
    }

    /** World-qualified block coordinates used to restore blocks replaced by cage barriers. */
    private record BlockPosition(World world, int x, int y, int z) { }

    /** Places the cages and starts the countdown with its initial subtitle and sound. */
    @Override
    public void onStart() {
        setCageState(true);
        timer.reset();
        if (timer.start()) {
            showCountdown(countdown);
            playSound(COUNTDOWN_SOUND);
        } else {
            setCageState(false);
        }
    }

    /** Stops the countdown and restores every block replaced by a cage. */
    @Override
    public void onEnd(String reason) {
        Timer.tryStop(timer);
        setCageState(false);
    }

    /** Stops the countdown and restores cage blocks if the owning plugin is disabled. */
    @Override
    public void onDisable() {
        Timer.tryStop(timer);
        setCageState(false);
    }

    /**
     * Returns the configured countdown duration in seconds.
     *
     * @return countdown duration
     */
    public int getCountdown() {
        return countdown;
    }

    /**
     * Returns the remaining countdown time in whole seconds.
     *
     * @return remaining whole seconds
     */
    public int getTimeLeft() {
        return (int) timer.getTimeLeft() / 1000;
    }

    // Prevent breaking blocks while the cages are active, except for players in creative mode.
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerBreakBlock(BlockBreakEvent event) {
        if(!active || event.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }

        World mapWorld = getGame().getGameComponentOptional(GameMap.class).map(GameMap::getWorld).orElse(null);
        if(mapWorld != null && event.getBlock().getWorld().getUID() != mapWorld.getUID()) {
            return;
        }

        event.setCancelled(true);
    }
}
