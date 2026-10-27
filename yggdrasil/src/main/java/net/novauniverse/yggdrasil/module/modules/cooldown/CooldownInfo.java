package net.novauniverse.yggdrasil.module.modules.cooldown;

import org.bukkit.NamespacedKey;

import java.util.Objects;
import java.util.UUID;

/** Immutable snapshot of one active player cooldown. */
public record CooldownInfo(UUID playerId, NamespacedKey key, CooldownTimeMode timeMode,
						   long timeLeftTicks, long timeLeftMillis) {
	public CooldownInfo {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(timeMode, "timeMode");
		if (timeLeftTicks < 0 || timeLeftMillis < 0) {
			throw new IllegalArgumentException("Cooldown time left values cannot be negative.");
		}
	}
}

