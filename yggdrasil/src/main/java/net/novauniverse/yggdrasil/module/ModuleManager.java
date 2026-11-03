package net.novauniverse.yggdrasil.module;

import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.NamespacedKey;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;

/** Owns module registration, lifecycle, dependency ordering, and listener registrations. */
public final class ModuleManager implements Listener, AutoCloseable {
    private final Yggdrasil plugin;
    private final Map<Class<? extends YggdrasilModule>, ModuleEntry> modules = new LinkedHashMap<>();
    private boolean closed;

    /**
     * Creates the manager and registers its plugin-lifecycle listener.
     *
     * @param plugin Yggdrasil plugin instance that owns the manager
     */
    public ModuleManager(Yggdrasil plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Returns whether the given module class has been registered.
     *
     * @param moduleClass module implementation class
     * @return {@code true} if the class is registered
     */
    public synchronized boolean isRegistered(Class<? extends YggdrasilModule> moduleClass) {
        return modules.containsKey(Objects.requireNonNull(moduleClass, "moduleClass"));
    }

    /**
     * Returns whether a module with the given namespaced key has been registered.
     *
     * @param namespacedKey module key to look up
     * @return {@code true} if a module with that key is registered
     */
    public synchronized boolean isRegistered(String namespacedKey) {
        return findEntry(namespacedKey) != null;
    }

    /**
     * Registers and loads a module without enabling it.
     *
     * @param owner plugin that owns the module
     * @param moduleClass concrete module class to instantiate
     * @param <T> module type
     * @return the registered module instance
     */
    public synchronized <T extends YggdrasilModule> T registerModule(
            Plugin owner, Class<T> moduleClass) {
        return registerModule(owner, moduleClass, false);
    }

    /**
     * Registers and loads a module, optionally enabling it after loading.
     *
     * @param owner plugin that owns the module
     * @param moduleClass concrete module class to instantiate
     * @param autoEnable whether to enable the module after loading
     * @param <T> module type
     * @return the registered module instance
     */
    public synchronized <T extends YggdrasilModule> T registerModule(
            Plugin owner, Class<T> moduleClass, boolean autoEnable) {
        ensureOpen();
        ensureMainThread();
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(moduleClass, "moduleClass");
        if (!owner.isEnabled()) {
            throw new IllegalStateException("Cannot register a module for a disabled plugin: " + owner.getName());
        }
        if (modules.containsKey(moduleClass)) {
            throw new IllegalArgumentException("Module class is already registered: " + moduleClass.getName());
        }

        T module = instantiate(moduleClass);
        NamespacedKey key = new NamespacedKey(owner, module.getName().toLowerCase(Locale.ROOT));
        if (findEntry(key.toString()) != null) {
            throw new IllegalArgumentException("A module is already registered with key " + key + ".");
        }
        module.attach(owner, key);
        ModuleEntry entry = new ModuleEntry(module);
        modules.put(moduleClass, entry);
        plugin.getYggdrasilLogger().info("Module", "Registering " + key + ".");
        plugin.getYggdrasilLogger().info("Module", "Loading " + key + ".");
        try {
            module.onLoad();
        } catch (RuntimeException | Error exception) {
            String failureReason = failureReason(exception);
            module.recordStartupFailure(failureReason);
            entry.state = State.FAILED;
            try {
                module.onDisable();
            } catch (RuntimeException | Error cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            logModuleFailure(entry, "failed to load: " + failureReason, exception);
            return module;
        }
        if (autoEnable && entry.state != State.FAILED) {
            enableModule(moduleClass);
        }
        return module;
    }

    /**
     * Returns an immutable snapshot of all registered modules in registration order.
     *
     * @return registered module instances
     */
    public synchronized List<YggdrasilModule> getModules() {
        return modules.values().stream().map(entry -> entry.module).toList();
    }

    /**
     * Returns a registered module by class, or {@code null} if it is not registered.
     *
     * @param moduleClass module implementation class
     * @param <T> module type
     * @return registered module instance, or {@code null}
     */
    public synchronized <T extends YggdrasilModule> T getModule(Class<T> moduleClass) {
        Objects.requireNonNull(moduleClass, "moduleClass");
        ModuleEntry entry = modules.get(moduleClass);
        return entry == null ? null : moduleClass.cast(entry.module);
    }

    /**
     * Returns a registered module by namespaced key, or {@code null} if absent.
     *
     * @param namespacedKey module key to look up
     * @return registered module instance, or {@code null}
     */
    public synchronized YggdrasilModule getModule(String namespacedKey) {
        ModuleEntry entry = findEntry(namespacedKey);
        return entry == null ? null : entry.module;
    }

    /**
     * Enables a registered module and its dependencies.
     *
     * @param moduleClass module implementation class
     */
    public synchronized void enableModule(Class<? extends YggdrasilModule> moduleClass) {
        ensureOpen();
        ensureMainThread();
        enable(findEntry(Objects.requireNonNull(moduleClass, "moduleClass")), new LinkedHashSet<>());
    }

    /**
     * Enables a registered module and its dependencies by namespaced key.
     *
     * @param namespacedKey registered module key
     */
    public synchronized void enableModule(String namespacedKey) {
        ensureOpen();
        ensureMainThread();
        enable(findEntry(namespacedKey), new LinkedHashSet<>());
    }

    /**
     * Requires a registered module, enabling it and its dependencies if it is not already enabled.
     *
     * @param moduleClass module implementation class
     * @param <T> module type
     * @return the enabled module instance
     * @throws IllegalStateException if the module has not been registered
     */
    public synchronized <T extends YggdrasilModule> T require(Class<T> moduleClass) {
        ensureOpen();
        ensureMainThread();
        Objects.requireNonNull(moduleClass, "moduleClass");
        ModuleEntry entry = modules.get(moduleClass);
        if (entry == null) {
            throw new IllegalStateException("Module has not been registered: " + moduleClass.getName());
        }
        enable(entry, new LinkedHashSet<>());
        return moduleClass.cast(entry.module);
    }

    /**
     * Requires a registered module by namespaced key, enabling it and its dependencies if necessary.
     *
     * @param namespacedKey registered module key
     * @return the enabled module instance
     * @throws IllegalStateException if no module is registered with that key
     */
    public synchronized YggdrasilModule require(String namespacedKey) {
        ensureOpen();
        ensureMainThread();
        ModuleEntry entry = findEntry(namespacedKey);
        if (entry == null) {
            throw new IllegalStateException("Module has not been registered: " + namespacedKey);
        }
        enable(entry, new LinkedHashSet<>());
        return entry.module;
    }

    /**
     * Disables a module and any enabled modules that depend on it.
     *
     * @param moduleClass module implementation class
     */
    public synchronized void disableModule(Class<? extends YggdrasilModule> moduleClass) {
        ensureMainThread();
        disable(findEntry(Objects.requireNonNull(moduleClass, "moduleClass")), new LinkedHashSet<>());
    }

    /**
     * Disables a module and its enabled dependents by namespaced key.
     *
     * @param namespacedKey registered module key
     */
    public synchronized void disableModule(String namespacedKey) {
        ensureMainThread();
        disable(findEntry(namespacedKey), new LinkedHashSet<>());
    }

    /**
     * Returns whether the specified registered module is enabled.
     *
     * @param moduleClass module implementation class
     * @return {@code true} if the module is registered and enabled
     */
    public synchronized boolean isEnabled(Class<? extends YggdrasilModule> moduleClass) {
        ModuleEntry entry = modules.get(Objects.requireNonNull(moduleClass, "moduleClass"));
        return entry != null && entry.state == State.ENABLED;
    }

    /**
     * Returns whether the module with the specified key is enabled.
     *
     * @param namespacedKey registered module key
     * @return {@code true} if the module is registered and enabled
     */
    public synchronized boolean isEnabled(String namespacedKey) {
        ModuleEntry entry = findEntry(namespacedKey);
        return entry != null && entry.state == State.ENABLED;
    }

    /**
     * Returns a registered module by class as an optional.
     *
     * @param moduleClass module implementation class
     * @param <T> module type
     * @return optional containing the module if registered
     */
    public synchronized <T extends YggdrasilModule> Optional<T> optional(Class<T> moduleClass) {
        return Optional.ofNullable(getModule(moduleClass));
    }

    /**
     * Returns a registered module by namespaced key as an optional.
     *
     * @param namespacedKey registered module key
     * @return optional containing the module if registered
     */
    public synchronized Optional<YggdrasilModule> optional(String namespacedKey) {
        return Optional.ofNullable(getModule(namespacedKey));
    }

    /**
     * Returns a module by class as an optional only if it is enabled.
     *
     * @param moduleClass module implementation class
     * @param <T> module type
     * @return optional containing the module if enabled
     */
    public synchronized <T extends YggdrasilModule> Optional<T> enabledOptional(Class<T> moduleClass) {
        return Optional.ofNullable(getModuleIfEnabled(moduleClass));
    }

    /**
     * Returns a module by namespaced key as an optional only if it is enabled.
     *
     * @param namespacedKey registered module key
     * @return optional containing the module if enabled
     */
    public synchronized Optional<YggdrasilModule> enabledOptional(String namespacedKey) {
        return Optional.ofNullable(getModuleIfEnabled(namespacedKey));
    }

    /**
     * Returns a module by class only if it is enabled.
     *
     * @param moduleClass module implementation class
     * @param <T> module type
     * @return the module, or {@code null} if absent or not enabled
     */
    public synchronized <T extends YggdrasilModule> T getModuleIfEnabled(Class<T> moduleClass) {
        return isEnabled(moduleClass) ? getModule(moduleClass) : null;
    }

    /**
     * Returns a module by namespaced key only if it is enabled.
     *
     * @param namespacedKey registered module key
     * @return the module, or {@code null} if absent or not enabled
     */
    public synchronized YggdrasilModule getModuleIfEnabled(String namespacedKey) {
        ModuleEntry entry = findEntry(namespacedKey);
        return entry != null && entry.state == State.ENABLED ? entry.module : null;
    }

    /**
     * Finds and registers annotated modules under a package owned by the supplied plugin.
     *
     * @param owner plugin whose class loader and ownership are used
     * @param packageName package to scan, including subpackages
     * @return number of newly discovered modules registered
     */
    public synchronized int scanForModules(Plugin owner, String packageName) {
        ensureOpen();
        ensureMainThread();
        Objects.requireNonNull(owner, "owner");
        String normalizedPackage = Objects.requireNonNull(packageName, "packageName").trim();
        if (normalizedPackage.isEmpty()) {
            throw new IllegalArgumentException("Package name cannot be blank.");
        }
        String packagePath = normalizedPackage.replace('.', '/');
        Set<String> classNames = new LinkedHashSet<>();
        try {
            Enumeration<URL> resources = owner.getClass().getClassLoader().getResources(packagePath);
            while (resources.hasMoreElements()) {
                collectClassNames(resources.nextElement(), packagePath, classNames);
            }
        } catch (IOException | URISyntaxException exception) {
            throw new IllegalStateException("Could not scan package " + normalizedPackage + ".", exception);
        }

        Map<Class<? extends YggdrasilModule>, Boolean> discoveredModules = new LinkedHashMap<>();
        for (String className : classNames) {
            try {
                Class<?> discovered = Class.forName(className, false, owner.getClass().getClassLoader());
                if (!YggdrasilModule.class.isAssignableFrom(discovered) || discovered == YggdrasilModule.class
                        || Modifier.isAbstract(discovered.getModifiers()) || discovered.isInterface()) {
                    continue;
                }
                AutoLoad autoLoad = discovered.getAnnotation(AutoLoad.class);
                if (autoLoad == null) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Class<? extends YggdrasilModule> moduleClass = (Class<? extends YggdrasilModule>) discovered;
                if (isRegistered(moduleClass)) {
                    continue;
                }
                registerModule(owner, moduleClass, false);
                discoveredModules.put(moduleClass, autoLoad.autoEnable());
            } catch (ClassNotFoundException | LinkageError | RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not load auto-load module class " + className + ".", exception);
            }
        }
        discoveredModules.forEach((moduleClass, autoEnable) -> {
            if (!autoEnable) {
                return;
            }
            try {
                enableModule(moduleClass);
            } catch (RuntimeException | LinkageError exception) {
                plugin.getLogger().log(Level.WARNING, "Could not auto-enable module " + moduleClass.getName() + ".", exception);
            }
        });
        return discoveredModules.size();
    }

    /**
     * Unregisters a module after disabling it and any enabled dependents.
     *
     * @param moduleClass module implementation class
     */
    public synchronized void unregisterModule(Class<? extends YggdrasilModule> moduleClass) {
        ensureMainThread();
        ModuleEntry entry = modules.get(Objects.requireNonNull(moduleClass, "moduleClass"));
        if (entry == null) {
            return;
        }
        disable(entry, new LinkedHashSet<>());
        modules.remove(moduleClass);
        plugin.getYggdrasilLogger().info("Module", "Unregistered " + entry.module.getKey() + ".");
    }

    /**
     * Unregisters a module by key after disabling it and its dependents.
     *
     * @param namespacedKey registered module key
     */
    public synchronized void unregisterModule(String namespacedKey) {
        ModuleEntry entry = findEntry(namespacedKey);
        if (entry != null) {
            unregisterModule(entry.module.getClass().asSubclass(YggdrasilModule.class));
        }
    }

    /**
     * Removes modules owned by a plugin when that plugin is disabled.
     *
     * @param event plugin-disable event
     */
    @EventHandler
    public synchronized void onPluginDisable(PluginDisableEvent event) {
        removeOwnedModules(event.getPlugin());
    }

    /** Disables and unregisters every module, then releases this manager's listener. */
    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        ensureMainThread();
        for (ModuleEntry entry : List.copyOf(modules.values())) {
            try {
                disable(entry, new LinkedHashSet<>());
            } catch (RuntimeException | Error exception) {
                plugin.getLogger().log(Level.SEVERE, "Could not disable module " + entry.module.getKey() + ".", exception);
            }
        }
        for (ModuleEntry entry : List.copyOf(modules.values())) {
            plugin.getYggdrasilLogger().info("Module", "Unregistered " + entry.module.getKey() + ".");
        }
        modules.clear();
        closed = true;
        HandlerList.unregisterAll(this);
    }

    /** Disables and removes every module belonging to the supplied plugin. */
    private void removeOwnedModules(Plugin owner) {
        for (ModuleEntry entry : List.copyOf(modules.values())) {
            if (entry.module.getPlugin() != owner) {
                continue;
            }
            try {
                disable(entry, new LinkedHashSet<>());
            } catch (RuntimeException | Error exception) {
                plugin.getLogger().log(Level.SEVERE, "Could not disable module " + entry.module.getKey() + ".", exception);
            }
            modules.remove(entry.module.getClass());
            plugin.getYggdrasilLogger().info("Module", "Unregistered " + entry.module.getKey() + ".");
        }
    }

    /** Enables dependencies recursively while detecting cycles and tracking rollback. */
    private boolean enable(ModuleEntry entry, Set<Class<? extends YggdrasilModule>> path) {
        if (entry == null) {
            throw new IllegalArgumentException("Module is not registered.");
        }
        if (entry.state == State.ENABLED) {
            return true;
        }
        if (entry.state == State.FAILED) {
            return false;
        }
        Class<? extends YggdrasilModule> moduleClass = entry.module.getClass().asSubclass(YggdrasilModule.class);
        if (!path.add(moduleClass) || entry.state == State.ENABLING) {
            throw new IllegalStateException("Circular module dependency involving " + entry.module.getKey() + ".");
        }
        if (entry.state == State.DISABLING) {
            throw new IllegalStateException("Cannot enable a module while it is disabling: " + entry.module.getKey());
        }
        entry.state = State.ENABLING;
        boolean hookStarted = false;
        try {
            for (Class<? extends YggdrasilModule> dependencyClass : entry.module.getDependencies()) {
                if (!modules.containsKey(dependencyClass)) {
                    throw new IllegalStateException("Module " + entry.module.getKey() + " requires unregistered module "
                            + dependencyClass.getName() + ".");
                }
            }
            for (Class<? extends YggdrasilModule> dependencyClass : entry.module.getDependencies()) {
                ModuleEntry dependency = modules.get(dependencyClass);
                if (!enable(dependency, path)) {
                    String failureReason = "Dependency " + dependency.module.getKey()
                            + " failed to start for " + entry.module.getKey() + ".";
                    entry.module.recordStartupFailure(failureReason);
                    entry.state = State.FAILED;
                    logModuleFailure(entry, "failed to start: " + failureReason, null);
                    return false;
                }
            }
            plugin.getYggdrasilLogger().info("Module", "Enabling " + entry.module.getKey() + ".");
            hookStarted = true;
            entry.module.beginStartup();
            try {
                entry.module.onEnable();
            } catch (YggdrasilModule.StartupFailureException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                throw entry.module.fail(exception.getClass().getName(), exception);
            } finally {
                entry.module.finishStartup();
            }
            if (entry.module instanceof Listener listener) {
                plugin.getServer().getPluginManager().registerEvents(listener, entry.module.getPlugin());
                entry.listenerRegistered = true;
            }
            entry.state = State.ENABLED;
            return true;
        } catch (RuntimeException | Error exception) {
            if (entry.listenerRegistered && entry.module instanceof Listener listener) {
                HandlerList.unregisterAll(listener);
                entry.listenerRegistered = false;
            }
            if (hookStarted) {
                try {
                    entry.module.onDisable();
                } catch (RuntimeException | Error disableException) {
                    exception.addSuppressed(disableException);
                }
            }
            String failureReason = failureReason(exception);
            entry.module.recordStartupFailure(failureReason);
            entry.state = State.FAILED;
            logModuleFailure(entry, "failed to start: " + failureReason, exception);
            return false;
        } finally {
            path.remove(moduleClass);
        }
    }

    /** Disables enabled dependents before the selected module. */
    private void disable(ModuleEntry entry, Set<Class<? extends YggdrasilModule>> path) {
        if (entry == null || entry.state == State.LOADED || entry.state == State.FAILED) {
            return;
        }
        Class<? extends YggdrasilModule> moduleClass = entry.module.getClass().asSubclass(YggdrasilModule.class);
        if (!path.add(moduleClass)) {
            throw new IllegalStateException("Circular module dependency involving " + entry.module.getKey() + ".");
        }
        if (entry.state == State.ENABLING) {
            throw new IllegalStateException("Cannot disable a module while it is enabling: " + entry.module.getKey());
        }
        if (entry.state == State.DISABLING) {
            return;
        }
        entry.state = State.DISABLING;
        try {
            for (ModuleEntry candidate : List.copyOf(modules.values())) {
                if (candidate.state != State.LOADED && candidate.module.getDependencies().contains(moduleClass)) {
                    disable(candidate, path);
                }
            }
            if (entry.state != State.LOADED) {
                plugin.getYggdrasilLogger().info("Module", "Disabling " + entry.module.getKey() + ".");
                if (entry.listenerRegistered && entry.module instanceof Listener listener) {
                    HandlerList.unregisterAll(listener);
                    entry.listenerRegistered = false;
                }
                try {
                    entry.module.onDisable();
                } catch (RuntimeException | Error exception) {
                    logModuleFailure(entry, "failed to disable: " + failureReason(exception), exception);
                } finally {
                    entry.state = State.LOADED;
                }
            }
        } finally {
            path.remove(moduleClass);
        }
    }

    /** Finds a module entry by parsing and comparing its namespaced key. */
    private ModuleEntry findEntry(String namespacedKey) {
        NamespacedKey key = NamespacedKey.fromString(Objects.requireNonNull(namespacedKey, "namespacedKey"));
        if (key == null) {
            throw new IllegalArgumentException("Invalid namespaced module key: " + namespacedKey);
        }
        for (ModuleEntry entry : modules.values()) {
            if (entry.module.getKey().equals(key)) {
                return entry;
            }
        }
        return null;
    }

    /** Finds a module entry by implementation class. */
    private ModuleEntry findEntry(Class<? extends YggdrasilModule> moduleClass) {
        return modules.get(moduleClass);
    }

    private static String failureReason(Throwable exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getName() : message;
    }

    private void logModuleFailure(ModuleEntry entry, String message, Throwable exception) {
        plugin.getYggdrasilLogger().error("Module", "Module " + entry.module.getKey() + " " + message);
        if (exception != null) {
            exception.printStackTrace();
        }
    }

    /** Constructs a concrete module using its no-argument constructor. */
    private static <T extends YggdrasilModule> T instantiate(Class<T> moduleClass) {
        if (!YggdrasilModule.class.isAssignableFrom(moduleClass) || moduleClass.isInterface()
                || Modifier.isAbstract(moduleClass.getModifiers())) {
            throw new IllegalArgumentException("Module class must be a concrete YggdrasilModule: " + moduleClass.getName());
        }
        Constructor<T> constructor;
        try {
            constructor = moduleClass.getDeclaredConstructor();
        } catch (NoSuchMethodException exception) {
            throw new IllegalArgumentException("Cannot register module " + moduleClass.getName()
                    + ": it must declare a no-argument constructor.", exception);
        }

        try {
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            String detail = cause.getMessage();
            throw new IllegalArgumentException("The constructor for module " + moduleClass.getName()
                    + " threw " + cause.getClass().getSimpleName()
                    + (detail == null || detail.isBlank() ? "." : ": " + detail), cause);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            throw new IllegalArgumentException("Could not access or invoke the no-argument constructor for module "
                    + moduleClass.getName() + ".", exception);
        }
    }

    /** Adds class names found in a package directory or JAR resource. */
    private static void collectClassNames(URL resource, String packagePath, Set<String> classNames)
            throws IOException, URISyntaxException {
        if (resource.getProtocol().equals("file")) {
            Path directory = Path.of(resource.toURI());
            try (var files = Files.walk(directory)) {
                files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".class"))
                        .forEach(file -> classNames.add(className(packagePath,
                                directory.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/"))));
            }
        } else if (resource.getProtocol().equals("jar")) {
            JarURLConnection connection = (JarURLConnection) resource.openConnection();
            connection.setUseCaches(false);
            try (JarFile jar = connection.getJarFile()) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(packagePath + "/") && name.endsWith(".class")) {
                        classNames.add(name.substring(0, name.length() - 6).replace('/', '.'));
                    }
                }
            }
        }
    }

    /** Converts a package-relative class-file path to a fully qualified class name. */
    private static String className(String packagePath, String relativeClassPath) {
        String fullClassPath = packagePath + "/" + relativeClassPath;
        return fullClassPath.substring(0, fullClassPath.length() - 6).replace('/', '.');
    }

    /** Throws if this manager has already been closed. */
    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The module manager is closed.");
        }
    }

    /** Throws if a module lifecycle operation is not on the server thread. */
    private void ensureMainThread() {
        if (!plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Module lifecycle operations must run on the server's main thread.");
        }
    }

    /** Internal lifecycle state of a registered module. */
    private enum State {
        /** Constructed, loaded, or disabled. */
        LOADED,
        /** Startup failed; the module must be re-registered before retrying. */
        FAILED,
        /** Its enable hook is currently running. */
        ENABLING,
        /** Fully enabled with listeners registered. */
        ENABLED,
        /** Its disable hook is currently running. */
        DISABLING
    }

    /** Tracks one module and its current lifecycle state. */
    private static final class ModuleEntry {
        private final YggdrasilModule module;
        private State state = State.LOADED;
        private boolean listenerRegistered;

        /** Creates a lifecycle entry for a loaded module instance. */
        private ModuleEntry(YggdrasilModule module) {
            this.module = module;
        }
    }
}



