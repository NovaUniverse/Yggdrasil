package net.novauniverse.yggdrasil.module;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Base class for a runtime-managed Yggdrasil module. */
public abstract class YggdrasilModule {
    private final String name;
    private final Set<Class<? extends YggdrasilModule>> dependencies = new LinkedHashSet<>();
    private Plugin plugin;
    private NamespacedKey key;

    protected YggdrasilModule(String name) {
        String moduleName = Objects.requireNonNull(name, "name").trim();
        if (moduleName.isEmpty()) {
            throw new IllegalArgumentException("Module name cannot be blank.");
        }
        this.name = moduleName;
    }

    /** Declares a module that must be registered before this module can be enabled. */
    protected final void addDependency(Class<? extends YggdrasilModule> dependency) {
        dependencies.add(Objects.requireNonNull(dependency, "dependency"));
    }

    public final String getName() {
        return name;
    }

    /** Returns the plugin-specific key assigned when this module is registered. */
    public final NamespacedKey getKey() {
        if (key == null) {
            throw new IllegalStateException("This module has not been registered.");
        }
        return key;
    }

    public final Plugin getPlugin() {
        if (plugin == null) {
            throw new IllegalStateException("This module has not been registered.");
        }
        return plugin;
    }

    public final Set<Class<? extends YggdrasilModule>> getDependencies() {
        return Collections.unmodifiableSet(dependencies);
    }

    final void attach(Plugin owner, NamespacedKey moduleKey) {
        if (plugin != null) {
            throw new IllegalStateException("This module instance is already registered.");
        }
        plugin = Objects.requireNonNull(owner, "owner");
        key = Objects.requireNonNull(moduleKey, "moduleKey");
    }

    /** Called once after the module has been constructed and registered. */
    public void onLoad() {
    }

    /** Called when this module is enabled, after its dependencies. */
    public void onEnable() {
    }

    /** Called when this module is disabled, before its dependencies. */
    public void onDisable() {
    }
}

