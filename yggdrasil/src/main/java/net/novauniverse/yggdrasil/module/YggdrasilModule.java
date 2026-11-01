package net.novauniverse.yggdrasil.module;

import net.novauniverse.yggdrasil.Yggdrasil;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

import java.io.Serial;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Base class for a runtime-managed Yggdrasil module. */
public abstract class YggdrasilModule {
    private static final StackWalker STACK_WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private final String name;
    private final Set<Class<? extends YggdrasilModule>> dependencies = new LinkedHashSet<>();
    private Plugin plugin;
    private NamespacedKey key;
    private boolean starting;
    private String startupFailureReason;

    /**
     * Creates a module with a name used to form its owner-specific key.
     *
     * @param name module name, which must not be blank
     */
    protected YggdrasilModule(String name) {
        String moduleName = Objects.requireNonNull(name, "name").trim();
        if (moduleName.isEmpty()) {
            throw new IllegalArgumentException("Module name cannot be blank.");
        }
        this.name = moduleName;
    }

    /**
     * Declares a module that must be registered before this module can be enabled.
     *
     * @param dependency required module class
     */
    protected final void addDependency(Class<? extends YggdrasilModule> dependency) {
        dependencies.add(Objects.requireNonNull(dependency, "dependency"));
    }

    /**
     * Returns this module's configured name.
     *
     * @return configured module name
     */
    public final String getName() {
        return name;
    }

    /**
     * Returns the plugin-specific key assigned when this module is registered.
     *
     * @return registered module key
     * @throws IllegalStateException if this module has not been registered
     */
    public final NamespacedKey getKey() {
        if (key == null) {
            throw new IllegalStateException("This module has not been registered.");
        }
        return key;
    }

    /**
     * Returns the plugin that owns this module after registration.
     *
     * @return owning plugin
     * @throws IllegalStateException if this module has not been registered
     */
    public final Plugin getPlugin() {
        if (plugin == null) {
            boolean calledFromConstructor = STACK_WALKER.walk(frames -> frames.anyMatch(frame ->
                    frame.getMethodName().equals("<init>") && frame.getDeclaringClass().isInstance(this)));
            if (calledFromConstructor) {
                throw new IllegalStateException("Cannot access the owning plugin from the "
                        + getClass().getSimpleName() + " constructor. Modules are attached after construction; "
                        + "access getPlugin() from onLoad() or a later lifecycle hook instead.");
            }
            throw new IllegalStateException("This module has not been registered.");
        }
        return plugin;
    }

    /**
     * Returns the module classes that must be enabled before this module.
     *
     * @return an unmodifiable view of the dependencies
     */
    public final Set<Class<? extends YggdrasilModule>> getDependencies() {
        return Collections.unmodifiableSet(dependencies);
    }

    /**
     * Returns whether this registered module is fully enabled.
     *
     * @return {@code true} if this module is registered and enabled
     */
    public final boolean isEnabled() {
        if (plugin == null) {
            return false;
        }
        Yggdrasil yggdrasil = Yggdrasil.getInstance();
        return yggdrasil != null
                && yggdrasil.getModuleManager().isEnabled(getClass().asSubclass(YggdrasilModule.class));
    }

    /** Enables this registered module and its dependencies through the module manager. */
    public final void enable() {
        Yggdrasil.getInstance().getModuleManager().enableModule(getClass().asSubclass(YggdrasilModule.class));
    }

    /** Disables this registered module and its enabled dependents through the module manager. */
    public final void disable() {
        Yggdrasil.getInstance().getModuleManager().disableModule(getClass().asSubclass(YggdrasilModule.class));
    }

    /**
     * Marks this module's current startup attempt as failed and aborts {@link #onEnable()}.
     * This may only be called while {@code onEnable()} is running.
     *
     * @param reason explanation of why startup cannot continue
     */
    protected final void fail(String reason) {
        throw fail(reason, null);
    }

    final StartupFailureException fail(String reason, Throwable cause) {
        if (!starting) {
            throw new IllegalStateException("A module can only fail while its onEnable() hook is running.");
        }
        String failureReason = Objects.requireNonNull(reason, "reason").trim();
        if (failureReason.isEmpty()) {
            throw new IllegalArgumentException("Failure reason cannot be blank.");
        }
        startupFailureReason = failureReason;
        return new StartupFailureException(failureReason, cause);
    }

    /**
     * Returns whether this module's startup has failed; a failed module must be re-registered to retry.
     *
     * @return {@code true} if startup failed
     */
    public final boolean hasStartupFailed() {
        return startupFailureReason != null;
    }

    /**
     * Returns the startup failure reason, or {@code null} if startup has not failed.
     *
     * @return startup failure reason, or {@code null} if startup has not failed
     */
    public final String getStartupFailureReason() {
        return startupFailureReason;
    }

    /** Associates this module instance with its owner and generated key. */
    final void attach(Plugin owner, NamespacedKey moduleKey) {
        if (plugin != null) {
            throw new IllegalStateException("This module instance is already registered.");
        }
        plugin = Objects.requireNonNull(owner, "owner");
        key = Objects.requireNonNull(moduleKey, "moduleKey");
    }

    final void beginStartup() {
        starting = true;
        startupFailureReason = null;
    }

    final void finishStartup() {
        starting = false;
    }

    final void recordStartupFailure(String reason) {
        startupFailureReason = Objects.requireNonNull(reason, "reason");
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

    static final class StartupFailureException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        StartupFailureException(String reason, Throwable cause) {
            super(reason, cause);
        }
    }
}

