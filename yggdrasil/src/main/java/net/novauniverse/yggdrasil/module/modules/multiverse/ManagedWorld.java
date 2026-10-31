package net.novauniverse.yggdrasil.module.modules.multiverse;

import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * A handle to a world owned or managed by {@link MultiverseManager}.
 * <p>
 * This is a lifecycle-aware wrapper, not a replacement for Bukkit's {@link World}. A Paper world
 * exists only while loaded; use {@link #getWorld()} to obtain it and {@link #load()} or
 * {@link #unload()} to control its lifecycle. Lifecycle operations must run on the server thread.
 */
public final class ManagedWorld {
	private final MultiverseManager manager;
	private final MultiverseManager.WorldDefinition definition;
	private World world;
	private Path worldPath;
	private boolean initialized;

	/** Creates a handle bound to the manager and its world definition. */
	ManagedWorld(MultiverseManager manager, MultiverseManager.WorldDefinition definition) {
		this.manager = Objects.requireNonNull(manager, "manager");
		this.definition = Objects.requireNonNull(definition, "definition");
	}

	/**
	 * Returns the logical name used to identify this managed world.
	 *
	 * @return logical world name
	 */
	public String getName() {
		return definition.name();
	}

	/**
	 * Returns the plugin whose namespace stores this world and whose disable event unloads it.
	 *
	 * @return owning plugin
	 */
	public Plugin getOwner() {
		return definition.owner();
	}

	/**
	 * Returns whether the world is retained after the manager shuts down.
	 *
	 * @return world retention policy
	 */
	public MultiverseManager.Retention getRetention() {
		return definition.retention();
	}

	/**
	 * Returns the player handling policy configured for this world, or empty to use the manager default.
	 *
	 * @return configured player-unload policy, if present
	 */
	public Optional<MultiverseManager.PlayerUnloadAction> getPlayerUnloadAction() {
		return Optional.ofNullable(definition.unloadPlayerAction());
	}

	/**
	 * Returns whether the underlying Paper world is currently loaded.
	 *
	 * @return {@code true} if the Paper world is loaded
	 */
	public boolean isLoaded() {
		manager.ensureEnabled();
		return world != null;
	}

	/**
	 * Returns the underlying Paper world while loaded.
	 *
	 * @return the loaded world, or empty if this handle is currently unloaded
	 */
	public Optional<World> getWorld() {
		manager.ensureEnabled();
		return Optional.ofNullable(world);
	}

	/**
	 * Returns the Paper-reported dimension storage path once it is known.
	 *
	 * @return dimension storage path, if known
	 */
	public Optional<Path> getWorldPath() {
		manager.ensureEnabled();
		return Optional.ofNullable(worldPath);
	}

	/**
	 * Loads this world and returns this handle.
	 *
	 * @return this managed-world handle
	 */
	public ManagedWorld load() {
		manager.loadWorld(getName());
		return this;
	}

	/**
	 * Unloads this world, saving it first, and applies its player unload policy.
	 *
	 * @return {@code true} if the world was unloaded
	 */
	public boolean unload() {
		return manager.unloadWorld(getName());
	}

	/**
	 * Unloads this world, optionally saving it first, and applies its player unload policy.
	 *
	 * @param save whether Paper should save the world as part of unloading
	 * @return {@code true} if the world was unloaded; {@code false} if Paper or player handling prevented it
	 */
	public boolean unload(boolean save) {
		return manager.unloadWorld(getName(), save);
	}

	MultiverseManager.WorldDefinition definition() {
		return definition;
	}

	MultiverseManager.PlayerUnloadAction unloadPlayerAction() {
		return definition.unloadPlayerAction();
	}

	World world() {
		return world;
	}

	void setWorld(World world) {
		this.world = world;
	}

	Path worldPath() {
		return worldPath;
	}

	void setWorldPath(Path worldPath) {
		this.worldPath = worldPath;
	}

	boolean hasBeenInitialized() {
		return initialized;
	}

	void markInitialized() {
		initialized = true;
	}

	void resetInitialization() {
		initialized = false;
	}
}



