package net.novauniverse.yggdrasil.async;

import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Async manager handles jumping in and out of async execution
 */
public class AsyncManager {
    /** Creates an async manager utility instance. */
    public AsyncManager() {
    }

    /**
     * Runs a task asynchronously. If called off the server thread, the task runs immediately on the current thread;
     * otherwise it is scheduled on the Bukkit async scheduler.
     * @param runnable the task to run
     */
    public static void runAsync(Runnable runnable) {
        Plugin plugin = getPlugin();
        if (isAsync()) {
            runnable.run();
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
        }
    }

    /**
     * Runs a task on the server thread. If called from the server thread, the task runs immediately;
     * otherwise it is scheduled on the Bukkit scheduler.
     * @param runnable the task to run
     */
    public static void runSync(Runnable runnable) {
        Plugin plugin = getPlugin();
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, runnable);
        }
    }

    /**
     * Check if the current thread is async or not
      * @return {@code true} if the current thread is asynchronous; otherwise {@code false}
     */
    public static boolean isAsync() {
        return !Bukkit.isPrimaryThread();
    }

    private static Plugin getPlugin() {
        Plugin plugin = Yggdrasil.getInstance();
        if (plugin == null || !plugin.isEnabled()) {
            throw new IllegalStateException("Yggdrasil must be enabled before scheduling tasks.");
        }
        return plugin;
    }
}
