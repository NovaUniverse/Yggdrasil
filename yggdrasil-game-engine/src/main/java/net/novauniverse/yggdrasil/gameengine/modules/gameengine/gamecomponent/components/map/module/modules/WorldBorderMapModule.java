package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.TimerTrigger;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.utils.JsonUtils;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.joml.Vector2d;
import org.jspecify.annotations.Nullable;

public class WorldBorderMapModule extends MapModule {
    private final Integer initialSize;
    private Double finalSize = 0D;
    private @Nullable Long shrinkDuration = null;
    private @Nullable Long startTime = null;
    private final Vector2d center;
    private @Nullable TimerTrigger startTrigger;

    public WorldBorderMapModule(Game game, JsonObject configuration) {
        super(game, configuration);

        this.initialSize = JsonUtils.requiredInt(configuration, "initial_size");

        JsonObject centerObj = JsonUtils.requiredObject(configuration, "center");
        double centerX = JsonUtils.requiredDouble(centerObj, "x");
        double centerZ = JsonUtils.requiredDouble(centerObj, "z");
        this.center = new Vector2d(centerX, centerZ);

        this.finalSize = JsonUtils.optionalDouble(configuration, "final_size");
        this.shrinkDuration = JsonUtils.optionalLong(configuration, "shrink_duration");
        this.startTime = JsonUtils.optionalLong(configuration, "start_time");

        // both shrinkDuration and startTime is needed or neither
        if((this.shrinkDuration == null) != (this.startTime == null)) {
            throw new IllegalArgumentException("WorldBorder module requires both 'shrink_duration' and 'start_time' to be specified together.");
        }
    }

    @Override
    public void onStart() {
        GameMap map = getGame().getGameComponent(GameMap.class);
        if (map == null) {
            YggdrasilGameEngine.getInstance().getYggdrasilLogger().error(
                    this.getClass().getName() + " could not find the GameMap component. Cannot create spawn cages.");
            return;
        }
        SpawnLocationMapModule spawnLocations = map.getMapModule(SpawnLocationMapModule.class);
        World world = map.getWorld();
        assert world != null : "WorldBorderMapModule requires a world to be set in the GameMap component.";
        WorldBorder border = world.getWorldBorder();
        border.setCenter(this.center.x, this.center.y);
        border.setSize(this.initialSize);

        if(startTime != null && shrinkDuration != null) {
            startTrigger = new TimerTrigger("worldborder_start", getGame().getPlugin(), startTime * 1000L, TimeMode.Milliseconds, () -> {
                Bukkit.getServer().broadcast(Component.text("⚠ ", NamedTextColor.GOLD)
                        .append(Component.text("World border", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                        .append(Component.text(" is now shrinking!", NamedTextColor.GRAY)));
                border.changeSize(finalSize, shrinkDuration * 20L);
            });
            getGame().addTrigger(startTrigger);
            startTrigger.start();
        }
    }

    @Override
    public void onEnd(String reason) {
        if(startTrigger != null) {
           startTrigger.stop();
        }
    }

    public Integer getInitialSize() {
        return initialSize;
    }

    public Double getFinalSize() {
        return finalSize;
    }

    public @Nullable Long getShrinkDuration() {
        return shrinkDuration;
    }

    public @Nullable Long getStartTime() {
        return startTime;
    }

    public Vector2d getCenter() {
        return center;
    }

    public @Nullable TimerTrigger getStartTrigger() {
        return startTrigger;
    }
}