package net.novauniverse.yggdrasil;

import net.novauniverse.yggdrasil.command.CommandManager;
import net.novauniverse.yggdrasil.command.CommandRegistration;
import net.novauniverse.yggdrasil.commands.YggdrasilCommand;
import net.novauniverse.yggdrasil.logging.LoggerManager;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import net.novauniverse.yggdrasil.module.ModuleManager;
import net.novauniverse.yggdrasil.module.modules.cooldown.CooldownManager;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public final class Yggdrasil extends JavaPlugin {
    private static Yggdrasil instance;
    private NmsMapper nmsMapper;
    private CommandManager commandManager;
    private ModuleManager moduleManager;
    private LoggerManager loggerManager;
    private YggdrasilLogger yggdrasilLogger;
    private final Set<Permission> registeredPermissions = new HashSet<>();

    public static Yggdrasil getInstance() {
        return instance;
    }

    public NmsMapper getNmsMapper() {
        if (nmsMapper == null) {
            throw new IllegalStateException("The NMS mapper has not been initialized.");
        }
        return nmsMapper;
    }

    public CommandManager getCommandManager() {
        if (commandManager == null) {
            throw new IllegalStateException("The command manager has not been initialized.");
        }
        return commandManager;
    }

    public ModuleManager getModuleManager() {
        if (moduleManager == null) {
            throw new IllegalStateException("The module manager has not been initialized.");
        }
        return moduleManager;
    }

    public LoggerManager getLoggerManager() {
        if (loggerManager == null) {
            throw new IllegalStateException("The logger manager has not been initialized.");
        }
        return loggerManager;
    }

    public YggdrasilLogger getYggdrasilLogger() {
        if (yggdrasilLogger == null) {
            throw new IllegalStateException("The Yggdrasil logger has not been initialized.");
        }
        return yggdrasilLogger;
    }

    public YggdrasilLogger createLogger() {
        return getLoggerManager().createLogger();
    }

    public YggdrasilLogger createLogger(String name) {
        return getLoggerManager().createLogger(name);
    }

    public Permission registerPermission(String permission) {
        return registerPermission(permission, PermissionDefault.OP);
    }

    public Permission registerPermission(String permission, PermissionDefault defaultValue) {
        return registerPermission(permission, defaultValue, "Yggdrasil permission");
    }

    /** Registers and returns a permission, leaving an already-registered node unchanged. */
    public Permission registerPermission(String permission, PermissionDefault defaultValue, String description) {
        if (!getServer().isPrimaryThread()) {
            throw new IllegalStateException("Permissions must be registered on the server's main thread.");
        }
        String permissionName = Objects.requireNonNull(permission, "permission").trim();
        if (permissionName.isEmpty()) {
            throw new IllegalArgumentException("Permission cannot be blank.");
        }
        PermissionDefault permissionDefault = Objects.requireNonNull(defaultValue, "defaultValue");
        String permissionDescription = Objects.requireNonNull(description, "description");
        Permission existing = getServer().getPluginManager().getPermission(permissionName);
        if (existing != null) {
            return existing;
        }
        Permission created = new Permission(permissionName, permissionDescription, permissionDefault);
        getServer().getPluginManager().addPermission(created);
        registeredPermissions.add(created);
        return created;
    }

    /** Registers an annotated command handler owned by Yggdrasil. */
    public CommandRegistration registerCommands(Object handler) {
        return getCommandManager().register(handler);
    }

    /** Registers an annotated handler on behalf of another plugin. */
    public CommandRegistration registerCommands(Plugin owner, Object handler) {
        return getCommandManager().register(owner, handler);
    }

    @Override
    public void onEnable() {
        instance = this;

        try {
            loggerManager = new LoggerManager(this);
        } catch (RuntimeException exception) {
            getLogger().severe("Could not initialize the Yggdrasil logger: " + exception);
            instance = null;
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        yggdrasilLogger = loggerManager.createLogger("Yggdrasil");

        String[] versionParts = Bukkit.getMinecraftVersion().split("[.-]");
        if (versionParts.length < 2) {
            yggdrasilLogger.critical("Could not determine the server's Minecraft major/minor version.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        String mapperVersion = "v" + versionParts[0] + "_" + versionParts[1];
        String mapperClassName = "net.novauniverse.yggdrasil.nms." + mapperVersion
                + ".NmsMapperV" + mapperVersion.substring(1);
        try {
            Class<?> mapperClass = Class.forName(mapperClassName, true, getClass().getClassLoader());
            nmsMapper = mapperClass.asSubclass(NmsMapper.class).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            yggdrasilLogger.critical("Could not load NMS mapper for Minecraft " + Bukkit.getMinecraftVersion()
                    + " (" + mapperClassName + "): " + exception);
            nmsMapper = null;
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        commandManager = new CommandManager(this);
        moduleManager = new ModuleManager(this);

        moduleManager.registerModule(this, CooldownManager.class);
        moduleManager.registerModule(this, TeamManager.class);

        registerCommands(new YggdrasilCommand(loggerManager, moduleManager));
    }

    @Override
    public void onDisable() {
        if (moduleManager != null) {
            moduleManager.close();
            moduleManager = null;
        }
        if (commandManager != null) {
            commandManager.close();
            commandManager = null;
        }
        if (loggerManager != null) {
            loggerManager.close();
            loggerManager = null;
        }
        yggdrasilLogger = null;
        for (Permission permission : registeredPermissions) {
            if (getServer().getPluginManager().getPermission(permission.getName()) == permission) {
                getServer().getPluginManager().removePermission(permission);
            }
        }
        registeredPermissions.clear();
        Bukkit.getScheduler().cancelTasks(this);
        nmsMapper = null;
        if (instance == this) {
            instance = null;
        }
        // TODO: Shut down the Yggdrasil core plugin.
    }
}

