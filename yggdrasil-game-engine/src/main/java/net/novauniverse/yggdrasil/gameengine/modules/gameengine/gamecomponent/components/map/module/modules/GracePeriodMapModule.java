package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.GameMap;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.task.DelayedRunner;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.task.Timer;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

import java.util.ArrayList;
import java.util.List;

/**
 * Temporarily prevents in-game players from damaging one another while a game starts.
 * The grace timer begins after the spawn-cage countdown when that map module is configured.
 */
public class GracePeriodMapModule extends MapModule implements Listener {
    private final int gracePeriodSeconds;
    private final List<Integer> warnings = new ArrayList<>();
    private boolean gracePeriodActive = true;
    private Timer timer = null;

    /**
     * Creates the module from its map configuration.
     *
     * @param game game that owns the module
     * @param configuration module configuration containing {@code grace_period_seconds} and optional {@code warnings}
     * @throws IllegalArgumentException if the duration or a warning is invalid
     */
    public GracePeriodMapModule(Game game, JsonObject configuration) {
        super(game, configuration);

        if(!configuration.has("grace_period_seconds") || !configuration.get("grace_period_seconds").isJsonPrimitive()) {
            throw new IllegalArgumentException("GracePeriod module requires a 'grace_period_seconds' integer in its configuration.");
        }
        this.gracePeriodSeconds = configuration.get("grace_period_seconds").getAsInt();
        if(this.gracePeriodSeconds < 1) {
            throw new IllegalArgumentException("GracePeriod module requires 'grace_period_seconds' to be a positive integer.");
        }

        // Optional warnings array, default empty
        if(configuration.has("warnings") && configuration.get("warnings").isJsonArray()) {
            configuration.getAsJsonArray("warnings").forEach(element -> {
                if(!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                    throw new IllegalArgumentException("Each warning must be an integer.");
                }
                int warning = element.getAsInt();
                if(warning < 1 || warning >= this.gracePeriodSeconds) {
                    throw new IllegalArgumentException("Warning must be a positive integer less than grace_period_seconds.");
                }
                warnings.add(warning);
            });
        }

        timer = new Timer(getGame().getPlugin(), 1000L * gracePeriodSeconds, TimeMode.Milliseconds);
        warnings.forEach(warning -> {
            timer.addHook(1000L * warning, () -> {
                Bukkit.getServer().broadcast(Component.text("⚠ ", NamedTextColor.GOLD)
                        .append(Component.text("Grace period", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                        .append(Component.text(" ends in ", NamedTextColor.GRAY))
                        .append(Component.text(warning + " seconds", NamedTextColor.GOLD).decorate(TextDecoration.BOLD))
                        .append(Component.text("!", NamedTextColor.GRAY)));
            });
        });

        timer.setCallback(() -> {
            Bukkit.getServer().broadcast(Component.text("✦ ", NamedTextColor.GREEN)
                    .append(Component.text("Grace period ended! ", NamedTextColor.GREEN).decorate(TextDecoration.BOLD))
                    .append(Component.text("PvP is now enabled.", NamedTextColor.GRAY)));
            gracePeriodActive = false;
        });
    }

    /** Starts the grace period, optionally after the spawn-cage countdown. */
    @Override
    public void onStart() {
        gracePeriodActive = true;
        Bukkit.getServer().broadcast(Component.text("✦ ", NamedTextColor.GOLD)
                .append(Component.text("PvP", NamedTextColor.RED).decorate(TextDecoration.BOLD))
                .append(Component.text(" is disabled for the first ", NamedTextColor.GRAY))
                .append(Component.text(gracePeriodSeconds + " seconds", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .append(Component.text(" of the game.", NamedTextColor.GRAY)));

        int initialDelay = 0;
        GameMap map = getGame().getGameComponent(GameMap.class);
        SpawnCagesMapModule spawnCages = map.getMapModule(SpawnCagesMapModule.class);
        if(spawnCages != null) {
            initialDelay = spawnCages.getCountdown();
        }

        DelayedRunner.run(this.getGame().getPlugin(), () -> {
            Timer.tryStart(timer);
        },initialDelay * 1000L, TimeMode.Milliseconds);

    }

    /** Stops the grace timer and disables grace-period protection. */
    @Override
    public void onEnd(String reason) {
        gracePeriodActive = false;
        Timer.tryStop(timer);
    }

    /**
     * Returns whether the grace period is currently active.
     *
     * @return {@code true} while PvP protection is active
     */
    public boolean isGracePeriodActive() {
        return gracePeriodActive;
    }

    /**
     * Returns the configured grace-period duration in seconds.
     *
     * @return configured duration
     */
    public int getGracePeriodSeconds() {
        return gracePeriodSeconds;
    }

    /**
     * Returns the configured warning times in seconds before the grace period ends.
     *
     * @return mutable warning-time list
     */
    public List<Integer> getWarnings() {
        return warnings;
    }

    /**
     * Returns the timer's remaining duration in milliseconds.
     *
     * @return remaining time
     */
    public long getTimeLeftMilliseconds() {
        if(timer == null) {
            return 0L;
        }
        return timer.getTimeLeft();
    }

    /**
     * Cancels damage from one in-game player to another while the grace period is active.
     *
     * @param event entity damage-by-entity event
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!gracePeriodActive
                || !(event.getEntity() instanceof Player victim)
                || !getGame().isPlayerInGame(victim)) {
            return;
        }

        Player attacker = null;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            attacker = player;
        }

        if (attacker != null && !attacker.equals(victim) && getGame().isPlayerInGame(attacker)) {
            event.setCancelled(true);
        }
    }

}
