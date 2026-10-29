package net.novauniverse.yggdrasil.module.modules.cooldown;

import org.bukkit.NamespacedKey;

import java.util.Objects;
import java.util.UUID;

/** Immutable snapshot of one active player cooldown.
 * @param playerId UUID of the player who owns the cooldown
 * @param key namespaced identifier of the cooldown
 * @param timeMode clock used to track its duration
 * @param timeLeftTicks remaining time expressed in ticks
 * @param timeLeftMillis remaining time expressed in milliseconds
 */
public record CooldownInfo(UUID playerId, NamespacedKey key, CooldownTimeMode timeMode,
						   long timeLeftTicks, long timeLeftMillis) {
	/** Validates the identity, mode, and non-negative remaining-time values. */
	public CooldownInfo {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(timeMode, "timeMode");
		if (timeLeftTicks < 0 || timeLeftMillis < 0) {
			throw new IllegalArgumentException("Cooldown time left values cannot be negative.");
		}
	}
}


