package net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger;

import net.novauniverse.yggdrasil.task.ExecutionMode;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.task.Timer;
import org.bukkit.plugin.Plugin;

import java.util.Objects;

/** Base class for game triggers scheduled using a countdown timer. */
public abstract class TimeTrigger extends Trigger {
    private long initialTime;
    private final TimeMode timeMode;
    private final Plugin plugin;
    private final Timer timer;
    private volatile boolean active;
    private volatile boolean paused;

    protected TimeTrigger(String id, Plugin plugin, long time, TimeMode timeMode, Runnable callback) {
        super(id, callback);
        if (time <= 0) {
            throw new IllegalArgumentException("Trigger time must be greater than zero.");
        }
        this.initialTime = time;
        this.timeMode = Objects.requireNonNull(timeMode, "timeMode");
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.timer = new Timer(this.plugin, time, timeMode, ExecutionMode.Sync, this::onTimerComplete);
    }

    /** Returns the configured initial delay in the selected time mode. */
    public final synchronized long getInitialTime() {
        return initialTime;
    }

    /**
     * Changes the trigger duration. A running countdown restarts from the new duration;
     * a paused countdown remains paused with the new duration available on resume.
     *
     * @param time new positive duration, in the configured time mode
     */
    public final synchronized void setTime(long time) {
        if (isDestroyed()) {
            return;
        }
        if (time <= 0) {
            throw new IllegalArgumentException("Trigger time must be greater than zero.");
        }
        initialTime = time;
        boolean shouldRun = active && !paused && plugin.isEnabled();
        timer.setTime(time);
        if (shouldRun && !timer.isRunning() && !timer.start()) {
            active = false;
        }
    }

    /** Returns the remaining countdown in the unit reported by {@link #getTimeMode()}. */
    public final long getTimeLeft() {
        return timer.getTimeLeft();
    }

    /** Returns the countdown's time unit. */
    public final TimeMode getTimeMode() {
        return timeMode;
    }

    /** Starts the countdown from its configured initial time. */
    @Override
    public synchronized boolean start() {
        if (isDestroyed()) {
            return false;
        }
        if (active && !paused) {
            return false;
        }
        timer.stop();
        timer.setTime(initialTime);
        paused = false;
        active = true;
        if (!timer.start()) {
            active = false;
            return false;
        }
        return true;
    }

    /** Stops and cancels the countdown. A later start begins from the initial time. */
    @Override
    public synchronized boolean stop() {
        if (isDestroyed()) {
            return false;
        }
        if (!active && !paused) {
            return false;
        }
        timer.stop();
        active = false;
        paused = false;
        return true;
    }

    /** Returns true while the countdown is actively advancing. */
    @Override
    public boolean isRunning() {
        return !isDestroyed() && active && !paused && plugin.isEnabled();
    }

    /** Returns whether the countdown is paused. */
    public final boolean isPaused() {
        return !isDestroyed() && paused;
    }

    /** Pauses the active countdown, returning false if it is not running. */
    public synchronized boolean pause() {
        if (isDestroyed()) {
            return false;
        }
        if (!isRunning()) {
            return false;
        }
        if (!timer.stop()) {
            return false;
        }
        paused = true;
        return true;
    }

    /** Resumes a paused countdown from its remaining time. */
    public synchronized boolean resume() {
        if (isDestroyed()) {
            return false;
        }
        if (!paused) {
            return false;
        }
        paused = false;
        if (!timer.start()) {
            paused = true;
            return false;
        }
        return true;
    }

    /** Manually fires this trigger and cancels any current countdown. */
    @Override
    public synchronized boolean trigger() {
        if (isDestroyed()) {
            return false;
        }
        timer.stop();
        active = false;
        paused = false;
        fireCallbacks();
        return true;
    }

    /** Called when the timer reaches zero. */
    protected abstract void onTimerComplete();

    /** Starts a fresh countdown while preserving the trigger's active state. */
    protected final synchronized boolean restartCountdown() {
        if (isDestroyed() || !active || paused) {
            return false;
        }
        timer.stop();
        timer.setTime(initialTime);
        if (timer.start()) {
            return true;
        }
        active = false;
        paused = false;
        return false;
    }

    /** Marks a one-shot countdown complete and invokes this trigger's callbacks. */
    protected final synchronized void finishTrigger() {
        if (isDestroyed()) {
            return;
        }
        timer.stop();
        active = false;
        paused = false;
        fireCallbacks();
    }

    /** Fires the registered callbacks. */
    protected final void fireTriggerCallbacks() {
        fireCallbacks();
    }

    @Override
    protected void onDestroy() {
        timer.stop();
        active = false;
        paused = false;
        super.onDestroy();
    }
}




