package net.novauniverse.yggdrasil.logging;

import java.util.Objects;

/** A named logger that routes messages through Yggdrasil's central logger manager. */
public final class YggdrasilLogger {
    private final LoggerManager manager;
    private final String defaultSystem;

    YggdrasilLogger(LoggerManager manager, String defaultSystem) {
        this.manager = Objects.requireNonNull(manager, "manager");
        this.defaultSystem = defaultSystem;
    }

    public void trace(String message) { log(LogLevel.TRACE, message); }
    public void trace(String system, String message) { log(LogLevel.TRACE, system, message); }
    public void debug(String message) { log(LogLevel.DEBUG, message); }
    public void debug(String system, String message) { log(LogLevel.DEBUG, system, message); }
    public void info(String message) { log(LogLevel.INFO, message); }
    public void info(String system, String message) { log(LogLevel.INFO, system, message); }
    public void warning(String message) { log(LogLevel.WARNING, message); }
    public void warning(String system, String message) { log(LogLevel.WARNING, system, message); }
    public void error(String message) { log(LogLevel.ERROR, message); }
    public void error(String system, String message) { log(LogLevel.ERROR, system, message); }
    public void critical(String message) { log(LogLevel.CRITICAL, message); }
    public void critical(String system, String message) { log(LogLevel.CRITICAL, system, message); }

    public void log(LogLevel level, String message) {
        log(level, defaultSystem, message);
    }

    /** Logs at a caller-selected level, optionally overriding this logger's default system. */
    public void log(LogLevel level, String system, String message) {
        manager.log(Objects.requireNonNull(level, "level"), system, Objects.requireNonNull(message, "message"));
    }

}

