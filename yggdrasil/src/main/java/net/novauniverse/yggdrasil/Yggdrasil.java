package net.novauniverse.yggdrasil;

import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class Yggdrasil extends JavaPlugin {
    private static Yggdrasil instance;
    private NmsMapper nmsMapper;

    public static Yggdrasil getInstance() {
        return instance;
    }

    public NmsMapper getNmsMapper() {
        if (nmsMapper == null) {
            throw new IllegalStateException("The NMS mapper has not been initialized.");
        }
        return nmsMapper;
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

        // TODO: Initialize the Yggdrasil core plugin.
    }

    @Override
    public void onDisable() {
        nmsMapper = null;
        if (instance == this) {
            instance = null;
        }
        // TODO: Shut down the Yggdrasil core plugin.
    }
}

