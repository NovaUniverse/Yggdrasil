package net.novauniverse.yggdrasil.task;

/** Selects whether a task interval is measured in server ticks or milliseconds. */
public enum TimeMode {
    /** Measures the interval in server ticks. */
    Ticks,
    /** Measures the interval in real elapsed milliseconds. */
    Milliseconds
}
