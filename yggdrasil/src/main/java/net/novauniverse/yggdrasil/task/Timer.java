package net.novauniverse.yggdrasil.task;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/** A plugin-owned countdown timer measured in ticks or milliseconds. */
public final class Timer {
    private final Plugin plugin;
    private final TimeMode timeMode;
    private final ExecutionMode executionMode;
    private final List<Hook> hooks = new ArrayList<>();
    private final PriorityQueue<Hook> pendingHooks = new PriorityQueue<>(
            Comparator.comparingLong((Hook hook) -> hook.nextTime).reversed()
                    .thenComparingLong(hook -> hook.order));
    private Runnable callback;
    private long initialTime;
    private long timeLeft;
    private long startedAtNanos;
    private long scheduledFromTime;
    private long generation;
    private long nextHookOrder;
    private long pendingDispatchGeneration = -1;
    private boolean running;
    private BukkitTask tickTask;
    private ScheduledTask millisecondTask;

    /**
     * Creates a synchronous timer measured in ticks.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in ticks
     */
    public Timer(Plugin plugin, long time) {
        this(plugin, time, TimeMode.Ticks, ExecutionMode.Sync);
    }

    /**
     * Creates a synchronous timer measured in ticks with an optional completion callback.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in ticks
     * @param callback callback invoked when the timer completes, or {@code null}
     */
    public Timer(Plugin plugin, long time, Runnable callback) {
        this(plugin, time, TimeMode.Ticks, ExecutionMode.Sync, callback);
    }

    /**
     * Creates a synchronous timer with the specified time mode.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in the selected mode
     * @param timeMode unit used to measure the duration
     */
    public Timer(Plugin plugin, long time, TimeMode timeMode) {
        this(plugin, time, timeMode, ExecutionMode.Sync);
    }

    /**
     * Creates a synchronous timer with the specified time mode and optional completion callback.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in the selected mode
     * @param timeMode unit used to measure the duration
     * @param callback callback invoked when the timer completes, or {@code null}
     */
    public Timer(Plugin plugin, long time, TimeMode timeMode, Runnable callback) {
        this(plugin, time, timeMode, ExecutionMode.Sync, callback);
    }

    /**
     * Creates a timer with the specified execution mode and tick timing.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in ticks
     * @param executionMode callback execution mode
     */
    public Timer(Plugin plugin, long time, ExecutionMode executionMode) {
        this(plugin, time, TimeMode.Ticks, executionMode);
    }

    /**
     * Creates a timer with the specified execution mode and an optional completion callback.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in ticks
     * @param executionMode callback execution mode
     * @param callback callback invoked when the timer completes, or {@code null}
     */
    public Timer(Plugin plugin, long time, ExecutionMode executionMode, Runnable callback) {
        this(plugin, time, TimeMode.Ticks, executionMode, callback);
    }

    /**
     * Creates a timer with the specified time mode and execution mode.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in the selected mode
     * @param timeMode unit used to measure the duration
     * @param executionMode callback execution mode
     */
    public Timer(Plugin plugin, long time, TimeMode timeMode, ExecutionMode executionMode) {
        this(plugin, time, timeMode, executionMode, null);
    }

    /**
     * Creates a timer with the specified modes and an optional completion callback.
     *
     * @param plugin plugin that owns the timer tasks
     * @param time initial duration in the selected mode
     * @param timeMode unit used to measure the duration
     * @param executionMode callback execution mode
     * @param callback callback invoked when the timer completes, or {@code null}
     */
    public Timer(Plugin plugin, long time, TimeMode timeMode, ExecutionMode executionMode, Runnable callback) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.timeMode = Objects.requireNonNull(timeMode, "timeMode");
        this.executionMode = Objects.requireNonNull(executionMode, "executionMode");
        this.callback = callback;
        validateTime(time);
        this.initialTime = time;
        this.timeLeft = time;
    }

    /**
     * Returns the remaining time in the configured time mode.
     *
     * @return remaining time
     */
    public synchronized long getTimeLeft() {
        if (!running) {
            return timeLeft;
        }
        if (!plugin.isEnabled()) {
            clearScheduledTasks();
            return timeLeft;
        }
        if (timeMode == TimeMode.Milliseconds) {
            long remaining = remainingMilliseconds();
            if (remaining == 0) {
                if (executionMode == ExecutionMode.Sync) {
                    finishAfterDelay(generation, scheduledFromTime);
                }
                return 0;
            }
            return remaining;
        }
        return timeLeft;
    }

    /**
     * Sets the initial time and resets the countdown, preserving whether it was running.
     *
     * @param time new initial duration in the configured mode
     */
    public synchronized void setTime(long time) {
        validateTime(time);
        boolean wasRunning = isRunning();
        if (wasRunning) {
            stop();
        }
        initialTime = time;
        timeLeft = time;
        resetHooks();
        if (wasRunning) {
            start();
        }
    }

    /**
     * Returns the timer's initial time in the configured time mode.
     *
     * @return initial duration
     */
    public synchronized long getTime() {
        return initialTime;
    }

    /**
     * Replaces the completion callback; pass {@code null} to remove it.
     *
     * @param callback completion callback, or {@code null} to remove it
     */
    public synchronized void setCallback(Runnable callback) {
        this.callback = callback;
    }

    /**
     * Registers a callback once when the remaining time crosses the specified value.
     *
     * @param time remaining-time threshold in the configured mode
     * @param hook callback to invoke at the threshold
     */
    public synchronized void addHook(long time, Runnable hook) {
        validateTime(time);
        addHook(new Hook(time, time, 0, false, Objects.requireNonNull(hook, "hook")));
    }

    /**
     * Registers a callback to run repeatedly at each interval of elapsed timer time.
     *
     * @param interval positive interval in the configured mode
     * @param hook callback to invoke at each interval
     */
    public synchronized void addRepeatingHook(long interval, Runnable hook) {
        if (interval <= 0) {
            throw new IllegalArgumentException("Timer hook interval must be greater than zero.");
        }
        Objects.requireNonNull(hook, "hook");
        long remaining = currentRemainingTime();
        long firstTime = remaining - interval;
        addHook(new Hook(firstTime, firstTime, interval, true, hook));
    }

    /** Removes every registered timer hook without changing the completion callback. */
    public synchronized void clearHooks() {
        if (hooks.isEmpty()) {
            return;
        }
        hooks.forEach(hook -> hook.active = false);
        hooks.clear();
        long previousNextTime = pendingHooks.isEmpty() ? 0 : pendingHooks.peek().nextTime;
        pendingHooks.clear();
        if (running && timeMode == TimeMode.Milliseconds && previousNextTime > 0) {
            cancelScheduledTasks();
            scheduleNextMillisecondWake(++generation);
        }
    }

    /**
     * Returns whether the countdown is currently active.
     *
     * @return {@code true} if the countdown is running
     */
    public synchronized boolean isRunning() {
        if (!running) {
            return false;
        }
        if (!plugin.isEnabled()) {
            clearScheduledTasks();
            return false;
        }
        if (timeMode == TimeMode.Milliseconds && getTimeLeft() == 0) {
            return false;
        }
        return running;
    }

    /**
     * Starts the countdown, returning false if already running or the owner is disabled.
     *
     * @return {@code true} if the timer was started
     */
    public synchronized boolean start() {
        if (isRunning() || !plugin.isEnabled() || timeLeft <= 0) {
            return false;
        }

        running = true;
        long taskGeneration = ++generation;
        if (timeMode == TimeMode.Ticks) {
            Runnable tick = () -> tick(taskGeneration);
            if (executionMode == ExecutionMode.Sync) {
                tickTask = Bukkit.getScheduler().runTaskTimer(plugin, tick, 1L, 1L);
            } else {
                tickTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, tick, 1L, 1L);
            }
        } else {
            startedAtNanos = System.nanoTime();
            scheduleNextMillisecondWake(taskGeneration);
        }
        return true;
    }

    /**
     * Stops the countdown, returning true only when it was running.
     *
     * @return {@code true} if the timer was running and stopped
     */
    public synchronized boolean stop() {
        if (!isRunning()) {
            return false;
        }
        if (timeMode == TimeMode.Milliseconds) {
            timeLeft = remainingMilliseconds();
        }
        running = false;
        generation++;
        cancelScheduledTasks();
        return true;
    }

    /** Resets to the initial time and preserves whether the countdown was running. */
    public synchronized void reset() {
        boolean wasRunning = isRunning();
        if (wasRunning) {
            stop();
        }
        timeLeft = initialTime;
        resetHooks();
        if (wasRunning) {
            start();
        }
    }

    private synchronized void tick(long taskGeneration) {
        if (!running || generation != taskGeneration || !plugin.isEnabled()) {
            return;
        }
        timeLeft--;
        fireHooksCrossed(timeLeft + 1, timeLeft, taskGeneration);
        if (!running || generation != taskGeneration) {
            return;
        }
        if (timeLeft <= 0) {
            complete(taskGeneration);
        }
    }

    private void finishAfterDelay(long taskGeneration, long fromTime) {
        Runnable process = () -> processMillisecondWake(taskGeneration, fromTime);
        if (executionMode == ExecutionMode.Async) {
            process.run();
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            process.run();
            return;
        }
        synchronized (this) {
            if (!running || generation != taskGeneration || pendingDispatchGeneration == taskGeneration) {
                return;
            }
            pendingDispatchGeneration = taskGeneration;
        }
        try {
            Bukkit.getScheduler().runTask(plugin, () -> {
                synchronized (this) {
                    if (pendingDispatchGeneration == taskGeneration) {
                        pendingDispatchGeneration = -1;
                    }
                }
                process.run();
            });
        } catch (IllegalPluginAccessException ignored) {
            synchronized (this) {
                if (pendingDispatchGeneration == taskGeneration) {
                    pendingDispatchGeneration = -1;
                }
                if (running && generation == taskGeneration) {
                    clearScheduledTasks();
                }
            }
        }
    }

    private synchronized void processMillisecondWake(long taskGeneration, long fromTime) {
        if (!running || generation != taskGeneration || !plugin.isEnabled()) {
            return;
        }
        long remaining = remainingMilliseconds();
        fireHooksCrossed(fromTime, remaining, taskGeneration);
        if (!running || generation != taskGeneration) {
            return;
        }
        if (remaining == 0) {
            complete(taskGeneration);
        } else {
            scheduleNextMillisecondWake(taskGeneration);
        }
    }

    private synchronized void scheduleNextMillisecondWake(long taskGeneration) {
        if (!running || generation != taskGeneration || !plugin.isEnabled()) {
            return;
        }
        long fromTime = remainingMilliseconds();
        scheduledFromTime = fromTime;
        if (fromTime == 0) {
            millisecondTask = Bukkit.getAsyncScheduler().runDelayed(
                    plugin, ignored -> finishAfterDelay(taskGeneration, fromTime), 1L, TimeUnit.MILLISECONDS);
            return;
        }
        long nextHookTime = pendingHooks.isEmpty() ? 0 : pendingHooks.peek().nextTime;
        long delay = Math.max(1L, fromTime - nextHookTime);
        millisecondTask = Bukkit.getAsyncScheduler().runDelayed(
                plugin, ignored -> finishAfterDelay(taskGeneration, fromTime), delay, TimeUnit.MILLISECONDS);
    }

    private synchronized void fireHooksCrossed(long fromTime, long toTime, long taskGeneration) {
        while (!pendingHooks.isEmpty()) {
            Hook hook = pendingHooks.peek();
            if (hook.nextTime >= fromTime || hook.nextTime < toTime) {
                return;
            }
            pendingHooks.poll();
            if (!hook.active) {
                continue;
            }
            if (!running || generation != taskGeneration || !plugin.isEnabled()) {
                return;
            }
            try {
                hook.callback.run();
            } catch (RuntimeException | Error exception) {
                plugin.getLogger().log(Level.SEVERE, "Timer hook callback failed.", exception);
            }
            if (!running || generation != taskGeneration || !plugin.isEnabled()) {
                return;
            }
            if (hook.repeating && hook.active) {
                hook.nextTime -= hook.interval;
                if (hook.nextTime >= 0) {
                    pendingHooks.add(hook);
                }
            }
        }
    }

    private synchronized void addHook(Hook hook) {
        hook.order = nextHookOrder++;
        hooks.add(hook);
        long remaining = currentRemainingTime();
        if (hook.nextTime >= 0 && hook.nextTime < remaining) {
            pendingHooks.add(hook);
        }
        if (running && timeMode == TimeMode.Milliseconds && pendingHooks.peek() == hook) {
            cancelScheduledTasks();
            scheduleNextMillisecondWake(++generation);
        }
    }

    private long currentRemainingTime() {
        return running && timeMode == TimeMode.Milliseconds ? remainingMilliseconds() : timeLeft;
    }

    private synchronized void complete(long taskGeneration) {
        if (!running || generation != taskGeneration) {
            return;
        }
        timeLeft = 0;
        running = false;
        generation++;
        pendingDispatchGeneration = -1;
        cancelScheduledTasks();
        if (callback != null && plugin.isEnabled()) {
            callback.run();
        }
    }

    private void clearScheduledTasks() {
        running = false;
        generation++;
        pendingDispatchGeneration = -1;
        tickTask = null;
        millisecondTask = null;
    }

    private void cancelScheduledTasks() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (millisecondTask != null) {
            millisecondTask.cancel();
            millisecondTask = null;
        }
    }

    private long remainingMilliseconds() {
        long remainingNanos = TimeUnit.MILLISECONDS.toNanos(timeLeft)
                - (System.nanoTime() - startedAtNanos);
        if (remainingNanos <= 0) {
            return 0;
        }
        long wholeMilliseconds = TimeUnit.NANOSECONDS.toMillis(remainingNanos);
        return wholeMilliseconds + (remainingNanos % 1_000_000 == 0 ? 0 : 1);
    }

    private static void validateTime(long time) {
        if (time < 0) {
            throw new IllegalArgumentException("Timer time must not be negative.");
        }
    }

    private void resetHooks() {
        pendingHooks.clear();
        long remaining = currentRemainingTime();
        for (Hook hook : hooks) {
            hook.active = true;
            hook.nextTime = hook.repeating ? remaining - hook.interval : hook.time;
            if (hook.nextTime >= 0 && hook.nextTime < remaining) {
                pendingHooks.add(hook);
            }
        }
    }

    private static final class Hook {
        private final long time;
        private final long interval;
        private final boolean repeating;
        private final Runnable callback;
        private long nextTime;
        private long order;
        private boolean active = true;

        private Hook(long time, long nextTime, long interval, boolean repeating, Runnable callback) {
            this.time = time;
            this.nextTime = nextTime;
            this.interval = interval;
            this.repeating = repeating;
            this.callback = callback;
        }
    }

    /**
     * Starts a timer if one is supplied.
     *
     * @param timer timer to start, or {@code null}
     * @return whether the timer was started
     */
    public static boolean tryStart(Timer timer) {
        if (timer == null) {
            return false;
        }
        return timer.start();
    }

    /**
     * Stops a timer if one is supplied.
     *
     * @param timer timer to stop, or {@code null}
     * @return whether the timer was running and stopped
     */
    public static boolean tryStop(Timer timer) {
        if (timer == null) {
            return false;
        }
        return timer.stop();
    }
}




