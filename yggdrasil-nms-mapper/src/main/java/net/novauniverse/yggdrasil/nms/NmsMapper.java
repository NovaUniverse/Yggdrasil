package net.novauniverse.yggdrasil.nms;

/** Provides version-specific server internals behind a shared command-mapping API. */
public abstract class NmsMapper {
	/** Creates a version-specific command mapper. */
	public NmsMapper() {
	}

	/**
	 * Registers a Bukkit command without exposing server command-map types to shared APIs.
	 *
	 * @param fallbackPrefix prefix used if the command label is already occupied
	 * @param command Bukkit command object to register
	 * @return whether the command registered without using a fallback prefix
	 */
	public abstract boolean registerCommand(String fallbackPrefix, Object command);

	/**
	 * Unregisters a command previously passed to {@link #registerCommand(String, Object)}.
	 *
	 * @param command Bukkit command object to unregister
	 */
	public abstract void unregisterCommand(Object command);
}

