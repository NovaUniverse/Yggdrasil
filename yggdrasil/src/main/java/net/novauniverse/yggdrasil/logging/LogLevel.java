package net.novauniverse.yggdrasil.logging;

/** Levels are ordered from least to most verbose so a threshold includes itself and more severe messages. */
public enum LogLevel {
    /** Suppresses all messages. */
    NONE(0),
    /** Highest-severity messages, typically indicating an unrecoverable problem. */
    CRITICAL(1),
    /** Error messages. */
    ERROR(2),
    /** Warnings about unexpected or potentially problematic behavior. */
    WARNING(3),
    /** General informational messages. */
    INFO(4),
    /** Diagnostic messages useful during debugging. */
    DEBUG(5),
    /** Most verbose diagnostic messages. */
    TRACE(6);

    private final int verbosity;

    /** Creates a level with its threshold ordering. */
    LogLevel(int verbosity) {
        this.verbosity = verbosity;
    }

    /**
     * Returns whether this message should pass a configured threshold.
     *
     * @param threshold configured minimum verbosity
     * @return {@code true} if this level is enabled by the threshold
     */
    public boolean isEnabledBy(LogLevel threshold) {
        return this != NONE && threshold != NONE && verbosity <= threshold.verbosity;
    }
}
