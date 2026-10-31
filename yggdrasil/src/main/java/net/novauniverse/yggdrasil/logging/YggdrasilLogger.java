package net.novauniverse.yggdrasil.logging;

import java.util.Objects;

/** A named logger that routes messages through Yggdrasil's central logger manager. */
public final class YggdrasilLogger {
    private final LoggerManager manager;
    private final String defaultSystem;

    /** Creates a logger routed through the given manager. */
    YggdrasilLogger(LoggerManager manager, String defaultSystem) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.defaultSystem = defaultSystem;
    }

    /**
     * Logs a trace message using this logger's default system.
     *
     * @param message message to log
     */
    public void trace(String message) { log(LogLevel.TRACE, message); }
    /**
     * Logs a trace message under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void trace(String system, String message) { log(LogLevel.TRACE, system, message); }
    /**
     * Logs a debug message using this logger's default system.
     *
     * @param message message to log
     */
    public void debug(String message) { log(LogLevel.DEBUG, message); }
    /**
     * Logs a debug message under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void debug(String system, String message) { log(LogLevel.DEBUG, system, message); }
    /**
     * Logs an informational message using this logger's default system.
     *
     * @param message message to log
     */
    public void info(String message) { log(LogLevel.INFO, message); }
    /**
     * Logs an informational message under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void info(String system, String message) { log(LogLevel.INFO, system, message); }
    /**
     * Logs a warning using this logger's default system.
     *
     * @param message message to log
     */
    public void warning(String message) { log(LogLevel.WARNING, message); }
    /**
     * Logs a warning under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void warning(String system, String message) { log(LogLevel.WARNING, system, message); }
    /**
     * Logs an error using this logger's default system.
     *
     * @param message message to log
     */
    public void error(String message) { log(LogLevel.ERROR, message); }
    /**
     * Logs an error under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void error(String system, String message) { log(LogLevel.ERROR, system, message); }
    /**
     * Logs a critical message using this logger's default system.
     *
     * @param message message to log
     */
    public void critical(String message) { log(LogLevel.CRITICAL, message); }
    /**
     * Logs a critical message under the specified system name.
     *
     * @param system system label
     * @param message message to log
     */
    public void critical(String system, String message) { log(LogLevel.CRITICAL, system, message); }

    /**
     * Logs at the selected level using this logger's default system.
     *
     * @param level severity to log at
     * @param message message to log
     */
    public void log(LogLevel level, String message) {
        log(level, defaultSystem, message);
    }

    /**
     * Logs at a caller-selected level, optionally overriding this logger's default system.
     *
     * @param level severity to log at
     * @param system system label override, or {@code null} to use the default
     * @param message message to log
     */
    public void log(LogLevel level, String system, String message) {
        manager.log(Objects.requireNonNull(level, "level"), system, Objects.requireNonNull(message, "message"));
    }

}

