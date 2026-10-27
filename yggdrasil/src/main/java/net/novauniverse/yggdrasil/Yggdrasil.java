package net.novauniverse.yggdrasil;

import net.novauniverse.yggdrasil.command.CommandManager;
import net.novauniverse.yggdrasil.command.CommandRegistration;
import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class Yggdrasil extends JavaPlugin {
    private static Yggdrasil instance;
    private NmsMapper nmsMapper;
    private CommandManager commandManager;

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

        String[] versionParts = Bukkit.getMinecraftVersion().split("[.-]");
        if (versionParts.length < 2) {
            getLogger().severe("Could not determine the server's Minecraft major/minor version.");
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
            getLogger().severe("Could not load NMS mapper for Minecraft " + Bukkit.getMinecraftVersion()
                    + " (" + mapperClassName + "): " + exception);
            nmsMapper = null;
            instance = null;
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        commandManager = new CommandManager(this);
    }

    @Override
    public void onDisable() {
        if (commandManager != null) {
            commandManager.close();
            commandManager = null;
        }
        Bukkit.getScheduler().cancelTasks(this);
        nmsMapper = null;
        if (instance == this) {
            instance = null;
        }
        // TODO: Shut down the Yggdrasil core plugin.
    }
}

