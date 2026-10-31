package net.novauniverse.yggdrasil.task;

import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.Bukkit;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Schedules one-shot callbacks with a configurable delay and execution mode. */
public final class DelayedRunner {
    private DelayedRunner() {
    }

    /**
     * Runs a callback synchronously after a delay measured in ticks, owned by Yggdrasil.
     *
     * @param callback callback to run
     * @param delay delay in ticks
     */
    public static void run(Runnable callback, long delay) {
        run(getYggdrasilPlugin(), callback, delay);
    }

    /**
     * Runs a callback synchronously after a delay measured in ticks.
     *
     * @param plugin plugin that owns the scheduled task
     * @param callback callback to run
     * @param delay delay in ticks
     */
    public static void run(Plugin plugin, Runnable callback, long delay) {
        run(plugin, callback, delay, TimeMode.Ticks, ExecutionMode.Sync);
    }

    /**
     * Runs a callback synchronously after the specified type of delay, owned by Yggdrasil.
     *
     * @param callback callback to run
     * @param delay delay in the selected time unit
     * @param type unit used to measure the delay
     */
    public static void run(Runnable callback, long delay, TimeMode type) {
        run(getYggdrasilPlugin(), callback, delay, type);
    }

    /**
     * Runs a callback synchronously after the specified type of delay.
     *
     * @param plugin plugin that owns the scheduled task
     * @param callback callback to run
     * @param delay delay in the selected time unit
     * @param type unit used to measure the delay
     */
    public static void run(Plugin plugin, Runnable callback, long delay, TimeMode type) {
        run(plugin, callback, delay, type, ExecutionMode.Sync);
    }

    /**
     * Runs a callback using the specified execution mode after a tick delay, owned by Yggdrasil.
     *
     * @param callback callback to run
     * @param delay delay in ticks
     * @param mode execution mode for the callback
     */
    public static void run(Runnable callback, long delay, ExecutionMode mode) {
        run(getYggdrasilPlugin(), callback, delay, TimeMode.Ticks, mode);
    }

    /**
     * Runs a callback using the specified execution mode after a tick delay.
     *
     * @param plugin plugin that owns the scheduled task
     * @param callback callback to run
     * @param delay delay in ticks
     * @param mode execution mode for the callback
     */
    public static void run(Plugin plugin, Runnable callback, long delay, ExecutionMode mode) {
        run(plugin, callback, delay, TimeMode.Ticks, mode);
    }

    /**
     * Runs a callback with the specified delay type and execution mode, owned by Yggdrasil.
     *
     * @param callback callback to run
     * @param delay delay in the selected time unit
     * @param type unit used to measure the delay
     * @param mode execution mode for the callback
     */
    public static void run(Runnable callback, long delay, TimeMode type, ExecutionMode mode) {
        run(getYggdrasilPlugin(), callback, delay, type, mode);
    }

    /**
     * Runs a callback with the specified delay type and execution mode.
     *
     * @param plugin plugin that owns the scheduled task
     * @param callback callback to run
     * @param delay delay in the selected time unit
     * @param type unit used to measure the delay
     * @param mode execution mode for the callback
     */
    public static void run(Plugin plugin, Runnable callback, long delay, TimeMode type, ExecutionMode mode) {
        Plugin owner = Objects.requireNonNull(plugin, "plugin");
        Runnable task = Objects.requireNonNull(callback, "callback");
        TimeMode timeMode = Objects.requireNonNull(type, "type");
        ExecutionMode executionMode = Objects.requireNonNull(mode, "mode");
        if (delay < 0) {
            throw new IllegalArgumentException("Delay must not be negative.");
        }
        if (!owner.isEnabled()) {
            throw new IllegalStateException("The owning plugin must be enabled to schedule a callback.");
        }

        if (timeMode == TimeMode.Ticks) {
            Runnable guardedTask = () -> runIfEnabled(owner, task);
            if (executionMode == ExecutionMode.Sync) {
                Bukkit.getScheduler().runTaskLater(owner, guardedTask, delay);
            } else {
                Bukkit.getScheduler().runTaskLaterAsynchronously(owner, guardedTask, delay);
            }
            return;
        }

        Bukkit.getAsyncScheduler().runDelayed(owner, ignored -> {
            if (!owner.isEnabled()) {
                return;
            }
            if (executionMode == ExecutionMode.Async) {
                task.run();
                return;
            }
            try {
                Bukkit.getScheduler().runTask(owner, () -> runIfEnabled(owner, task));
            } catch (IllegalPluginAccessException ignoredException) {
                // The owner may be disabled between the async delay and main-thread scheduling.
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private static void runIfEnabled(Plugin plugin, Runnable callback) {
        if (plugin.isEnabled()) {
            callback.run();
        }
    }

    private static Plugin getYggdrasilPlugin() {
        Yggdrasil plugin = Yggdrasil.getInstance();
        if (plugin == null || !plugin.isEnabled()) {
            throw new IllegalStateException("Yggdrasil must be enabled before scheduling callbacks.");
        }
        return plugin;
    }
}

