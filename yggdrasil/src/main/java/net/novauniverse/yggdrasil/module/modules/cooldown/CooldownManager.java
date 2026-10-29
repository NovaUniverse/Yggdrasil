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
import java.util.Locale;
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

    /** Creates the cooldown module. */
    public CooldownManager() {
        super("cooldown");
    }

    /** Starts periodic removal of expired cooldowns. */
    @Override
    public void onEnable() {
        cleanupTask = Bukkit.getScheduler().runTaskTimer(getPlugin(), this::purgeExpired, 20L, 20L);
    }

    /** Cancels cleanup and clears all tracked cooldowns when the module is disabled. */
    @Override
    public synchronized void onDisable() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
        cooldowns.clear();
    }

    /** Adds or replaces a cooldown. Tick durations are ticks; real-time durations are milliseconds. */
    public synchronized void setCooldown(Player player, NamespacedKey key, long duration, CooldownTimeMode timeMode) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(timeMode, "timeMode");
        requireEnabledOwner(key);
        if (duration <= 0L) {
            throw new IllegalArgumentException("Cooldown duration must be greater than zero.");
        }
        if (timeMode == CooldownTimeMode.TICKS && duration > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Tick cooldowns cannot exceed Integer.MAX_VALUE ticks.");
        }

        StoredCooldown cooldown = timeMode == CooldownTimeMode.TICKS
                ? new StoredCooldown(timeMode, Bukkit.getCurrentTick() + (int) duration, 0L)
                : new StoredCooldown(timeMode, 0,
                        System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(duration));
        cooldowns.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>()).put(key, cooldown);
    }

    /** Convenience method for a duration expressed in server ticks. */
    public void setCooldownTicks(Player player, NamespacedKey key, long durationTicks) {
        setCooldown(player, key, durationTicks, CooldownTimeMode.TICKS);
    }

    /** Convenience method for a duration expressed in real-time milliseconds. */
    public void setCooldownMillis(Player player, NamespacedKey key, long durationMillis) {
        setCooldown(player, key, durationMillis, CooldownTimeMode.REAL_TIME);
    }

    /** Convenience method for a real-time duration. */
    public synchronized void setCooldown(Player player, NamespacedKey key, Duration duration) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(duration, "duration");
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("Cooldown duration must be greater than zero.");
        }
        requireEnabledOwner(key);
        long expiresAtNanos = System.nanoTime() + duration.toNanos();
        StoredCooldown cooldown = new StoredCooldown(CooldownTimeMode.REAL_TIME, 0, expiresAtNanos);
        cooldowns.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>()).put(key, cooldown);
    }

    /** Returns whether the player currently has an active cooldown with this key. */
    public synchronized boolean hasCooldown(Player player, NamespacedKey key) {
        return findActive(player, key) != null;
    }

    /** Returns remaining ticks; real-time cooldowns are converted at the standard 20 ticks per second. */
    public synchronized long getTimeLeftTicks(Player player, NamespacedKey key) {
        StoredCooldown cooldown = findActive(player, key);
        if (cooldown == null) {
            return 0L;
        }
        return cooldown.timeMode == CooldownTimeMode.TICKS
                ? remainingTicks(cooldown)
                : ceilDiv(remainingNanos(cooldown), NANOS_PER_TICK_AT_20_TPS);
    }

    /** Returns remaining milliseconds; tick cooldowns are estimated at the standard 20 ticks per second. */
    public synchronized long getTimeLeftMillis(Player player, NamespacedKey key) {
        StoredCooldown cooldown = findActive(player, key);
        if (cooldown == null) {
            return 0L;
        }
        return cooldown.timeMode == CooldownTimeMode.REAL_TIME
                ? ceilDiv(remainingNanos(cooldown), 1_000_000L)
                : remainingTicks(cooldown) * 50L;
    }

    /** Removes a cooldown and returns whether an entry was present, including an expired entry. */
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

    /** Returns an immutable list of the player's currently active cooldowns. */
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

    /** Clears cooldowns in the given key's namespace for this player and returns the number removed. */
    public synchronized int clearCooldowns(Player player, NamespacedKey namespaceKey) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(namespaceKey, "namespaceKey");
        UUID playerId = player.getUniqueId();
        Map<NamespacedKey, StoredCooldown> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return 0;
        }
        String namespace = namespaceKey.getNamespace();
        int before = playerCooldowns.size();
        playerCooldowns.keySet().removeIf(key -> key.getNamespace().equals(namespace));
        int removed = before - playerCooldowns.size();
        if (playerCooldowns.isEmpty()) {
            cooldowns.remove(playerId);
        }
        return removed;
    }

    /** Clears all cooldowns for this player and returns the number removed. */
    public synchronized int clearCooldowns(Player player) {
        ensureMainThread();
        Objects.requireNonNull(player, "player");
        Map<NamespacedKey, StoredCooldown> removed = cooldowns.remove(player.getUniqueId());
        return removed == null ? 0 : removed.size();
    }

    /** Removes cooldowns belonging to the namespace of a plugin being disabled. */
    @EventHandler
    public synchronized void onPluginDisable(PluginDisableEvent event) {
        String disabledNamespace = event.getPlugin().getName().toLowerCase(Locale.ROOT);
        cooldowns.values().forEach(playerCooldowns ->
                playerCooldowns.keySet().removeIf(key -> key.getNamespace().equals(disabledNamespace)));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    /** Finds the cooldown and removes it if it has expired. */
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

    /** Removes expired entries and empty per-player maps. */
    private synchronized void purgeExpired() {
        cooldowns.values().forEach(playerCooldowns -> playerCooldowns.values().removeIf(this::isExpired));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    /** Determines expiration using the clock selected by the cooldown. */
    private boolean isExpired(StoredCooldown cooldown) {
        return cooldown.timeMode == CooldownTimeMode.TICKS
                ? remainingTicks(cooldown) <= 0L
                : remainingNanos(cooldown) <= 0L;
    }

    /** Calculates a non-negative number of ticks remaining. */
    private static long remainingTicks(StoredCooldown cooldown) {
        return Math.max(0, cooldown.expiresAtTick - Bukkit.getCurrentTick());
    }

    /** Calculates a non-negative duration remaining on the monotonic clock. */
    private static long remainingNanos(StoredCooldown cooldown) {
        return Math.max(0L, cooldown.expiresAtNanos - System.nanoTime());
    }

    /** Divides non-negative values while rounding any fraction up. */
    private static long ceilDiv(long dividend, long divisor) {
        return dividend / divisor + (dividend % divisor == 0L ? 0L : 1L);
    }

    /** Ensures the plugin named by a cooldown key exists and is enabled. */
    private static void requireEnabledOwner(NamespacedKey key) {
        Plugin owner = Bukkit.getPluginManager().getPlugin(key.getNamespace());
        if (owner == null) {
            throw new IllegalArgumentException("No plugin is registered for cooldown key namespace '"
                    + key.getNamespace() + "'.");
        }
        if (!owner.isEnabled()) {
            throw new IllegalStateException("Cannot set a cooldown for disabled plugin " + owner.getName() + ".");
        }
    }

    /** Ensures cooldown operations run on the server thread while this module is enabled. */
    private void ensureMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Cooldown operations must run on the server's main thread.");
        }
        if (cleanupTask == null) {
            throw new IllegalStateException("The cooldown module is not enabled.");
        }
    }

    /** Internal expiration data, storing either a tick or monotonic-time deadline. */
    private record StoredCooldown(CooldownTimeMode timeMode, int expiresAtTick, long expiresAtNanos) {
    }
}
