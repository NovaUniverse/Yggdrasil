package net.novauniverse.yggdrasil.task;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** A repeatable task owned by a plugin and cancelled automatically when that plugin disables. */
public final class Task {
    private final Plugin plugin;
    private final Runnable runnable;
    private final long interval;
    private final TimeMode timeMode;
    private final ExecutionMode executionMode;
    private BukkitTask bukkitTask;
    private ScheduledTask millisecondTask;

    /**
     * Creates a synchronous task with an interval measured in ticks.
     *
     * @param plugin plugin that owns the scheduled task
     * @param runnable callback to repeat
     * @param interval positive interval in ticks
     */
    public Task(Plugin plugin, Runnable runnable, long interval) {
        this(plugin, runnable, interval, TimeMode.Ticks, ExecutionMode.Sync);
    }

    /**
     * Creates a task with the specified time mode and synchronous execution.
     *
     * @param plugin plugin that owns the scheduled task
     * @param runnable callback to repeat
     * @param interval positive interval in the selected time mode
     * @param timeMode unit used to measure the interval
     */
    public Task(Plugin plugin, Runnable runnable, long interval, TimeMode timeMode) {
        this(plugin, runnable, interval, timeMode, ExecutionMode.Sync);
    }

    /**
     * Creates a task with the specified execution mode and tick interval.
     *
     * @param plugin plugin that owns the scheduled task
     * @param runnable callback to repeat
     * @param interval positive interval in ticks
     * @param executionMode whether the callback runs synchronously or asynchronously
     */
    public Task(Plugin plugin, Runnable runnable, long interval, ExecutionMode executionMode) {
        this(plugin, runnable, interval, TimeMode.Ticks, executionMode);
    }

    /**
     * Creates a task with the specified interval, time mode, and execution mode.
     *
     * @param plugin plugin that owns the scheduled task
     * @param runnable callback to repeat
     * @param interval positive interval in the selected time mode
     * @param timeMode unit used to measure the interval
     * @param executionMode whether the callback runs synchronously or asynchronously
     */
    public Task(Plugin plugin, Runnable runnable, long interval, TimeMode timeMode,
                ExecutionMode executionMode) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.runnable = Objects.requireNonNull(runnable, "runnable");
        if (interval <= 0) {
            throw new IllegalArgumentException("Task interval must be greater than zero.");
        }
        this.interval = interval;
        this.timeMode = Objects.requireNonNull(timeMode, "timeMode");
        this.executionMode = Objects.requireNonNull(executionMode, "executionMode");
    }

    /**
     * Starts the task, returning false if it is already running or its owner is disabled.
     *
     * @return {@code true} if the task was started
     */
    public synchronized boolean start() {
        if (isRunning()) {
            return false;
        }
        if (!plugin.isEnabled()) {
            return false;
        }

        Runnable callback = executionMode == ExecutionMode.Sync && timeMode == TimeMode.Milliseconds
                ? this::runOnServerThread
                : this::runIfActive;
        if (timeMode == TimeMode.Ticks) {
            if (executionMode == ExecutionMode.Sync) {
                bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, callback, interval, interval);
            } else {
                bukkitTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, callback, interval, interval);
            }
        } else {
            millisecondTask = Bukkit.getAsyncScheduler().runAtFixedRate(
                    plugin, ignored -> callback.run(), interval, interval, TimeUnit.MILLISECONDS);
        }
        return true;
    }

    /**
     * Stops the task, returning true only when a running task was stopped.
     *
     * @return {@code true} if a running task was stopped
     */
    public synchronized boolean stop() {
        if (!isRunning()) {
            return false;
        }
        if (bukkitTask != null) {
            bukkitTask.cancel();
            bukkitTask = null;
        }
        if (millisecondTask != null) {
            millisecondTask.cancel();
            millisecondTask = null;
        }
        return true;
    }

    /**
     * Returns whether the task has an active scheduled repetition.
     *
     * @return {@code true} if the task is currently scheduled
     */
    public synchronized boolean isRunning() {
        if (!plugin.isEnabled()) {
            clearCancelledTask();
            return false;
        }
        if (bukkitTask != null && bukkitTask.isCancelled()) {
            bukkitTask = null;
        }
        if (millisecondTask != null && millisecondTask.isCancelled()) {
            millisecondTask = null;
        }
        return bukkitTask != null || millisecondTask != null;
    }

    /** Stops and starts the task, resetting its initial delay to the configured interval. */
    public void restart() {
        stop();
        start();
    }

    private void runIfActive() {
        if (isRunning()) {
            runnable.run();
        }
    }

    private void runOnServerThread() {
        if (!isRunning()) {
            return;
        }
        try {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (isRunning()) {
                    runnable.run();
                }
            });
        } catch (IllegalPluginAccessException ignored) {
            // The owning plugin may have been disabled after the scheduler callback began.
        }
    }

    private void clearCancelledTask() {
        bukkitTask = null;
        millisecondTask = null;
    }

    /**
     * Starts a task if one is supplied.
     *
     * @param task task to start, or {@code null}
     * @return whether the task was started
     */
    public static boolean tryStart(@Nullable Task task) {
        if (task == null) {
            return false;
        }
        return task.start();
    }

    /**
     * Stops a task if one is supplied.
     *
     * @param task task to stop, or {@code null}
     * @return whether the task was running and stopped
     */
    public static boolean tryStop(@Nullable Task task) {
        if (task == null) {
            return false;
        }
        return task.stop();
    }
}

