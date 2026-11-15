package net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger;

import net.novauniverse.yggdrasil.task.TimeMode;
import org.bukkit.plugin.Plugin;

/** A one-shot game trigger that fires when its countdown expires. */
public final class TimerTrigger extends TimeTrigger {
    public TimerTrigger(String id, Plugin plugin, long time, Runnable callback) {
        this(id, plugin, time, TimeMode.Ticks, callback);
    }

    public TimerTrigger(String id, Plugin plugin, long time, TimeMode timeMode, Runnable callback) {
        super(id, plugin, time, timeMode, callback);
    }

    @Override
    protected void onTimerComplete() {
        finishTrigger();
    }
}

