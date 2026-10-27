package net.novauniverse.yggdrasil.module.modules.cooldown;

/** Selects whether a cooldown advances with server ticks or elapsed real time. */
public enum CooldownTimeMode {
    /** Duration values are measured in server ticks. */
    TICKS,
    /** Duration values are measured in milliseconds using a monotonic clock. */
    REAL_TIME
}

