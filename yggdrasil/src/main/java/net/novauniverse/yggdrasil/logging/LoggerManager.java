package net.novauniverse.yggdrasil.logging;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionDefault;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Owns logger output, configured thresholds, and per-player log subscriptions. */
public final class LoggerManager implements Listener, AutoCloseable {
    private static final String DEFAULT_PERMISSION_PREFIX = "yggdrasil.logger.default.";

    private final Yggdrasil plugin;
    private final File configFile;
    private final Map<UUID, LogLevel> playerOverrides = new ConcurrentHashMap<>();
    private final Map<LogLevel, NamedTextColor> colors = new EnumMap<>(LogLevel.class);
    private LogLevel consoleLevel;
    private volatile boolean closed;

    /**
     * Creates the manager, loads its configuration, and registers its player listener.
     *
     * @param plugin Yggdrasil plugin instance that owns the manager
     */
    public LoggerManager(Yggdrasil plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.configFile = new File(plugin.getDataFolder(), "logger.yml");
        colors.put(LogLevel.CRITICAL, NamedTextColor.DARK_RED);
        colors.put(LogLevel.ERROR, NamedTextColor.RED);
        colors.put(LogLevel.WARNING, NamedTextColor.YELLOW);
        colors.put(LogLevel.INFO, NamedTextColor.BLUE);
        colors.put(LogLevel.DEBUG, NamedTextColor.AQUA);
        colors.put(LogLevel.TRACE, NamedTextColor.LIGHT_PURPLE);
        for (LogLevel level : LogLevel.values()) {
            if (level != LogLevel.NONE) {
                plugin.registerPermission(DEFAULT_PERMISSION_PREFIX + level.name().toLowerCase(Locale.ROOT),
                        PermissionDefault.FALSE,
                        "Receive Yggdrasil " + level.name().toLowerCase(Locale.ROOT)
                                + " and more critical log messages by default");
            }
        }

        loadConfiguration();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Creates a logger without a default system label.
     *
     * @return new logger instance
     */
    public YggdrasilLogger createLogger() {
        return createLogger(null);
    }

    /**
     * Creates a logger that uses {@code name} as its default system label.
     *
     * @param name default system label, or {@code null} for none
     * @return new logger instance
     */
    public YggdrasilLogger createLogger(String name) {
        ensureOpen();
        String normalizedName = name == null || name.isBlank() ? null : name.trim();
        return new YggdrasilLogger(this, normalizedName);
    }

    /**
     * Returns the current console logging threshold.
     *
     * @return configured console threshold
     */
    public LogLevel getConsoleLevel() {
        return consoleLevel;
    }

    /**
     * Changes and persists the console logging threshold.
     *
     * @param level new console threshold
     */
    public void setConsoleLevel(LogLevel level) {
        ensureOpen();
        LogLevel updatedLevel = Objects.requireNonNull(level, "level");
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(configFile);
        configuration.set("level", updatedLevel.name());
        try {
            configuration.save(configFile);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save logger.yml", exception);
        }
        consoleLevel = updatedLevel;
    }

    /**
     * Returns a player's override, or the level implied by their permissions.
     *
     * @param player player whose threshold is queried
     * @return player override or permission-derived threshold
     */
    public LogLevel getPlayerLevel(Player player) {
        Objects.requireNonNull(player, "player");
        LogLevel override = playerOverrides.get(player.getUniqueId());
        return override == null ? defaultPlayerLevel(player) : override;
    }

    /**
     * Sets a temporary logging threshold override for a player.
     *
     * @param player player whose threshold is overridden
     * @param level temporary threshold
     */
    public void setPlayerLevel(Player player, LogLevel level) {
        ensureOpen();
        Objects.requireNonNull(player, "player");
        playerOverrides.put(player.getUniqueId(), Objects.requireNonNull(level, "level"));
    }

    /** Formats and dispatches a message to eligible console and player recipients. */
    void log(LogLevel level, String system, String message) {
        if (closed || level == LogLevel.NONE) {
            return;
        }
        Component formatted = format(level, system, message);
        Runnable output = () -> {
            if (level.isEnabledBy(consoleLevel)) {
                plugin.getServer().getConsoleSender().sendMessage(formatted);
            }
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (level.isEnabledBy(getPlayerLevel(player))) {
                    player.sendMessage(formatted);
                }
            }
        };
        if (plugin.getServer().isPrimaryThread()) {
            output.run();
        } else if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, output);
        }
    }

    /** Removes a player's temporary logging override when they leave.
     * @param event player-quit event
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        playerOverrides.remove(event.getPlayer().getUniqueId());
    }

    /** Stops logging, clears player overrides, and unregisters this manager's listeners. */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        playerOverrides.clear();
        HandlerList.unregisterAll(this);
    }

    /** Loads the configured console threshold, creating a default configuration if needed. */
    private void loadConfiguration() {
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(configFile);
        String configuredLevel = configuration.getString("level");
        if (!configuration.contains("level")) {
            consoleLevel = LogLevel.INFO;
            configuration.set("level", consoleLevel.name());
            try {
                File parent = configFile.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new IOException("Could not create plugin data directory: " + parent);
                }
                configuration.save(configFile);
            } catch (IOException exception) {
                throw new IllegalStateException("Could not create logger.yml", exception);
            }
            return;
        }
        try {
            consoleLevel = LogLevel.valueOf(Objects.requireNonNull(configuredLevel, "level").trim()
                    .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException exception) {
            plugin.getLogger().warning("Invalid level in logger.yml; using INFO.");
            consoleLevel = LogLevel.INFO;
            configuration.set("level", consoleLevel.name());
            try {
                configuration.save(configFile);
            } catch (IOException saveException) {
                throw new IllegalStateException("Could not update logger.yml", saveException);
            }
        }
    }

    /** Determines the player's default threshold from their Yggdrasil log permissions. */
    private static LogLevel defaultPlayerLevel(Player player) {
        LogLevel level = LogLevel.INFO;
        boolean foundPermission = false;
        for (LogLevel candidate : LogLevel.values()) {
            if (candidate == LogLevel.NONE) {
                continue;
            }
            String permission = DEFAULT_PERMISSION_PREFIX + candidate.name().toLowerCase(Locale.ROOT);
            if (!player.isPermissionSet(permission) || !player.hasPermission(permission)) {
                continue;
            }
            if (!foundPermission || candidate.ordinal() > level.ordinal()) {
                level = candidate;
            }
            foundPermission = true;
        }
        return level;
    }

    /** Builds a colored message component for display. */
    private Component format(LogLevel level, String system, String message) {
        Component line = Component.empty();
        if (system != null && !system.isBlank()) {
            line = line.append(Component.text("[", NamedTextColor.GRAY))
                    .append(Component.text(system, NamedTextColor.BLUE))
                    .append(Component.text("] ", NamedTextColor.GRAY));
        }
        return line.append(Component.text("[", NamedTextColor.GRAY))
                .append(Component.text(level.name(), colors.get(level)))
                .append(Component.text("] ", NamedTextColor.GRAY))
                .append(Component.text(message, NamedTextColor.WHITE));
    }

    /** Throws if this manager has already been closed. */
    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The Yggdrasil logger manager is closed.");
        }
    }
}

