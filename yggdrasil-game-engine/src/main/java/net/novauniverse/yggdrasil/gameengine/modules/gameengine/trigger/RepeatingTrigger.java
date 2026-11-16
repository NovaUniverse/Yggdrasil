package net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger;

import net.novauniverse.yggdrasil.task.TimeMode;
import org.bukkit.plugin.Plugin;

/** A game trigger that fires repeatedly at a configured interval until stopped. */
public final class RepeatingTrigger extends TimeTrigger {
    public RepeatingTrigger(String id, Plugin plugin, long interval, Runnable callback) {
        this(id, plugin, interval, TimeMode.Ticks, callback);
    }

    public RepeatingTrigger(String id, Plugin plugin, long interval, TimeMode timeMode, Runnable callback) {
        super(id, plugin, interval, timeMode, callback);
    }

    @Override
    public synchronized boolean trigger() {
        if (isDestroyed()) {
            return false;
        }
        if (isRunning()) {
            restartCountdown();
        }
        fireTriggerCallbacks();
        return true;
    }

    @Override
    protected void onTimerComplete() {
        try {
            fireTriggerCallbacks();
        } finally {
            if (isRunning()) {
                restartCountdown();
            }
        }
    }
}

