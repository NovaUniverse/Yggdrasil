package net.novauniverse.yggdrasil.logging;

/** Levels are ordered from least to most verbose so a threshold includes itself and more severe messages. */
public enum LogLevel {
    NONE(0),
    CRITICAL(1),
    ERROR(2),
    WARNING(3),
    INFO(4),
    DEBUG(5),
    TRACE(6);

    private final int verbosity;

    LogLevel(int verbosity) {
        this.verbosity = verbosity;
    }

    /** Returns whether this message should pass a configured threshold. */
    public boolean isEnabledBy(LogLevel threshold) {
        return this != NONE && threshold != NONE && verbosity <= threshold.verbosity;
    }
}
