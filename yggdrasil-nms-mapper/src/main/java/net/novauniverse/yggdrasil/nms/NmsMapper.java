package net.novauniverse.yggdrasil.nms;

public abstract class NmsMapper {
	/** Registers a Bukkit command without exposing server command-map types to shared APIs. */
	public abstract boolean registerCommand(String fallbackPrefix, Object command);

	/** Unregisters a command previously passed to {@link #registerCommand(String, Object)}. */
	public abstract void unregisterCommand(Object command);
}

