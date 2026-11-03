package net.novauniverse.yggdrasil.nms;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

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

	/**
	 * Sends packets that create a sidebar objective for one player and display it in the sidebar slot.
	 * The player's native scoreboard is not modified.
	 *
	 * @param player receiving player
	 * @param objectiveName unique objective identifier
	 * @param title objective title
	 * @param numbersVisible whether score numbers are shown
	 */
	public abstract void createSidebar(Player player, String objectiveName, Component title, boolean numbersVisible);

	/**
	 * Sends a packet updating an existing sidebar objective's title and number format.
	 *
	 * @param player receiving player
	 * @param objectiveName objective identifier
	 * @param title objective title
	 * @param numbersVisible whether score numbers are shown
	 */
	public abstract void updateSidebar(Player player, String objectiveName, Component title, boolean numbersVisible);

	/**
	 * Sends a packet removing a sidebar objective, which also clears its display slot and scores.
	 *
	 * @param player receiving player
	 * @param objectiveName objective identifier
	 */
	public abstract void removeSidebar(Player player, String objectiveName);

	/**
	 * Sends a packet creating or updating one sidebar row.
	 *
	 * @param player receiving player
	 * @param objectiveName objective identifier
	 * @param entry unique entry identifier
	 * @param content displayed row content
	 * @param score row score
	 * @param numbersVisible whether the score number is shown
	 */
	public abstract void setSidebarRow(Player player, String objectiveName, String entry, Component content,
									   int score, boolean numbersVisible);

	/**
	 * Sends a packet removing one sidebar row.
	 *
	 * @param player receiving player
	 * @param objectiveName objective identifier
	 * @param entry entry identifier
	 */
	public abstract void removeSidebarRow(Player player, String objectiveName, String entry);
}
