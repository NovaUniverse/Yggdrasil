package net.novauniverse.yggdrasil.module.modules.cooldown;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Allows tracking cooldowns by {@link org.bukkit.NamespacedKey} belonging to players.
 */
public final class CooldownManager extends YggdrasilModule implements Listener {
    private static final long NANOS_PER_TICK_AT_20_TPS = 50_000_000L;
    private final Map<UUID, Map<NamespacedKey, StoredCooldown>> cooldowns = new HashMap<>();
    private BukkitTask cleanupTask;

    /** Creates the cooldown-management module. */
    public CooldownManager() {
        super("cooldown");
    }

    /** Starts periodic removal of expired cooldowns. */
    @Override
    public void onEnable() {
        cleanupTask = Bukkit.getScheduler().runTaskTimer(getPlugin(), this::purgeExpired, 20L, 20L);
    }

    /** Cancels cleanup and discards cooldowns when the module is disabled. */
    @Override
    public void onDisable() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
        cooldowns.clear();
    }

    /**
     * Adds or replaces a cooldown. Tick durations are ticks; real-time durations are milliseconds.
     *
     * @param owner plugin that owns the cooldown
     * @param player player associated with the cooldown
     * @param key plugin-namespaced cooldown identifier
     * @param duration positive cooldown duration
     * @param timeMode clock used to measure the duration
     */
    public synchronized void setCooldown(Plugin owner, Player player, NamespacedKey key,
                                         long duration, CooldownTimeMode timeMode) {
        ensureMainThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(timeMode, "timeMode");
        if (duration <= 0L) {
            throw new IllegalArgumentException("Cooldown duration must be greater than zero.");
        }
        if (timeMode == CooldownTimeMode.TICKS && duration > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Tick cooldowns cannot exceed Integer.MAX_VALUE ticks.");
        }

        StoredCooldown cooldown = timeMode == CooldownTimeMode.TICKS
                ? new StoredCooldown(owner, timeMode, Bukkit.getCurrentTick() + (int) duration, 0L)
                : new StoredCooldown(owner, timeMode, 0,
                        System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(duration));
        cooldowns.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>()).put(key, cooldown);
    }

    /**
     * Adds or replaces a cooldown measured in server ticks.
     *
     * @param owner plugin that owns the cooldown
     * @param player player associated with the cooldown
     * @param key plugin-namespaced cooldown identifier
     * @param durationTicks positive duration in ticks
     */
    public void setCooldownTicks(Plugin owner, Player player, NamespacedKey key, long durationTicks) {
        setCooldown(owner, player, key, durationTicks, CooldownTimeMode.TICKS);
    }

    /**
     * Adds or replaces a cooldown measured in real-time milliseconds.
     *
     * @param owner plugin that owns the cooldown
     * @param player player associated with the cooldown
     * @param key plugin-namespaced cooldown identifier
     * @param durationMillis positive duration in milliseconds
     */
    public void setCooldownMillis(Plugin owner, Player player, NamespacedKey key, long durationMillis) {
        setCooldown(owner, player, key, durationMillis, CooldownTimeMode.REAL_TIME);
    }

    /**
     * Adds or replaces a cooldown measured in real time.
     *
     * @param owner plugin that owns the cooldown
     * @param player player associated with the cooldown
     * @param key plugin-namespaced cooldown identifier
     * @param duration positive real-time duration
     */
    public void setCooldown(Plugin owner, Player player, NamespacedKey key, Duration duration) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("Cooldown duration must be greater than zero.");
        }
        setCooldownMillis(owner, player, key, duration.toMillis());
    }

    /**
     * Returns whether the player currently has an active cooldown with this key.
     *
     * @param player player to check
     * @param key cooldown identifier
     * @return {@code true} if an active cooldown exists
     */
    public synchronized boolean hasCooldown(Player player, NamespacedKey key) {
        return findActive(player, key) != null;
    }

    /**
     * Returns remaining ticks; real-time cooldowns are converted at the standard 20 ticks per second.
     *
     * @param player player whose cooldown is checked
     * @param key cooldown identifier
     * @return remaining ticks, or zero when no active cooldown exists
     */
    public synchronized long getTimeLeftTicks(Player player, NamespacedKey key) {
        StoredCooldown cooldown = findActive(player, key);
        if (cooldown == null) {
            return 0L;
        }
        return cooldown.timeMode == CooldownTimeMode.TICKS
                ? remainingTicks(cooldown)
                : ceilDiv(remainingNanos(cooldown), NANOS_PER_TICK_AT_20_TPS);
    }

    /**
     * Returns remaining milliseconds; tick cooldowns are estimated at the standard 20 ticks per second.
     *
     * @param player player whose cooldown is checked
     * @param key cooldown identifier
     * @return remaining milliseconds, or zero when no active cooldown exists
     */
    public synchronized long getTimeLeftMillis(Player player, NamespacedKey key) {
        StoredCooldown cooldown = findActive(player, key);
        if (cooldown == null) {
            return 0L;
        }
        return cooldown.timeMode == CooldownTimeMode.REAL_TIME
                ? ceilDiv(remainingNanos(cooldown), 1_000_000L)
                : remainingTicks(cooldown) * 50L;
    }

    /**
     * Removes a cooldown and returns whether an entry was present, including an expired entry.
     *
     * @param player player whose cooldown is removed
     * @param key cooldown identifier
     * @return {@code true} if an entry was removed
     */
    public synchronized boolean deleteCooldown(Player player, NamespacedKey key) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(key, "key");
        UUID playerId = player.getUniqueId();
        Map<NamespacedKey, StoredCooldown> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return false;
        }
        boolean removed = playerCooldowns.remove(key) != null;
        if (playerCooldowns.isEmpty()) {
            cooldowns.remove(playerId);
        }
        return removed;
    }

    /**
     * Returns an immutable list of the player's currently active cooldowns.
     *
     * @param player player whose cooldowns are listed
     * @return active cooldown information
     */
    public synchronized List<CooldownInfo> getCooldowns(Player player) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        UUID playerId = player.getUniqueId();
        Map<NamespacedKey, StoredCooldown> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return List.of();
        }

        List<CooldownInfo> active = new ArrayList<>();
        Iterator<Map.Entry<NamespacedKey, StoredCooldown>> iterator = playerCooldowns.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<NamespacedKey, StoredCooldown> entry = iterator.next();
            StoredCooldown cooldown = entry.getValue();
            long ticksLeft = cooldown.timeMode == CooldownTimeMode.TICKS
                    ? remainingTicks(cooldown)
                    : ceilDiv(remainingNanos(cooldown), NANOS_PER_TICK_AT_20_TPS);
            long millisLeft = cooldown.timeMode == CooldownTimeMode.REAL_TIME
                    ? ceilDiv(remainingNanos(cooldown), 1_000_000L)
                    : remainingTicks(cooldown) * 50L;
            if (ticksLeft <= 0L && millisLeft <= 0L) {
                iterator.remove();
                continue;
            }
            active.add(new CooldownInfo(playerId, entry.getKey(), cooldown.timeMode,
                    ticksLeft, millisLeft));
        }
        if (playerCooldowns.isEmpty()) {
            cooldowns.remove(playerId);
        }
        return List.copyOf(active);
    }

    /**
     * Clears cooldowns set by the given plugin for this player and returns the number removed.
     *
     * @param player player whose cooldowns are cleared
     * @param owner plugin whose cooldowns are removed
     * @return number of removed cooldowns
     */
    public synchronized int clearCooldowns(Player player, Plugin owner) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(owner, "owner");
        UUID playerId = player.getUniqueId();
        Map<NamespacedKey, StoredCooldown> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return 0;
        }
        int before = playerCooldowns.size();
        playerCooldowns.values().removeIf(cooldown -> cooldown.owner == owner);
        int removed = before - playerCooldowns.size();
        if (playerCooldowns.isEmpty()) {
            cooldowns.remove(playerId);
        }
        return removed;
    }

    /**
     * Clears all cooldowns for this player and returns the number removed.
     *
     * @param player player whose cooldowns are cleared
     * @return number of removed cooldowns
     */
    public synchronized int clearCooldowns(Player player) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Map<NamespacedKey, StoredCooldown> removed = cooldowns.remove(player.getUniqueId());
        return removed == null ? 0 : removed.size();
    }

    /**
     * Removes cooldowns belonging to a plugin when that plugin is disabled.
     *
     * @param event plugin-disable event
     */
    @EventHandler
    public synchronized void onPluginDisable(PluginDisableEvent event) {
        Plugin disabledPlugin = event.getPlugin();
        cooldowns.values().forEach(playerCooldowns ->
                playerCooldowns.values().removeIf(cooldown -> cooldown.owner == disabledPlugin));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    private StoredCooldown findActive(Player player, NamespacedKey key) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(key, "key");
        UUID playerId = player.getUniqueId();
        Map<NamespacedKey, StoredCooldown> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return null;
        }
        StoredCooldown cooldown = playerCooldowns.get(key);
        if (cooldown != null && isExpired(cooldown)) {
            playerCooldowns.remove(key);
            if (playerCooldowns.isEmpty()) {
                cooldowns.remove(playerId);
            }
            return null;
        }
        return cooldown;
    }

    private void purgeExpired() {
        cooldowns.values().forEach(playerCooldowns -> playerCooldowns.values().removeIf(this::isExpired));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    private boolean isExpired(StoredCooldown cooldown) {
        return cooldown.timeMode == CooldownTimeMode.TICKS
                ? remainingTicks(cooldown) <= 0L
                : remainingNanos(cooldown) <= 0L;
    }

    private static long remainingTicks(StoredCooldown cooldown) {
        return Math.max(0, cooldown.expiresAtTick - Bukkit.getCurrentTick());
    }

    private static long remainingNanos(StoredCooldown cooldown) {
        return Math.max(0L, cooldown.expiresAtNanos - System.nanoTime());
    }

    private static long ceilDiv(long dividend, long divisor) {
        return dividend / divisor + (dividend % divisor == 0L ? 0L : 1L);
    }

    private void ensureMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Cooldown operations must run on the server's main thread.");
        }
    }

    private record StoredCooldown(Plugin owner, CooldownTimeMode timeMode, int expiresAtTick, long expiresAtNanos) {
    }
}
