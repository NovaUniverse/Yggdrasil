package net.novauniverse.yggdrasil.module.modules.customitems;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/** Context for a custom item's right-click use. */
public final class CustomItemUseContext {
	private final Player player;
	private final EquipmentSlot hand;
	private final ItemStack itemStack;
	private final PlayerInteractEvent event;

	CustomItemUseContext(Player player, EquipmentSlot hand, ItemStack itemStack, PlayerInteractEvent event) {
		this.player = Objects.requireNonNull(player, "player");
		this.hand = Objects.requireNonNull(hand, "hand");
		this.itemStack = Objects.requireNonNull(itemStack, "itemStack").clone();
		this.event = Objects.requireNonNull(event, "event");
	}

	/** @return player who used the item */
	public Player getPlayer() {
		return player;
	}

	/** @return hand containing the used item */
	public EquipmentSlot getHand() {
		return hand;
	}

	/**
	 * Returns a copy of the stack as it was when the use handler was called.
	 *
	 * @return used item stack snapshot
	 */
	public ItemStack getItemStack() {
		return itemStack.clone();
	}

	/** @return original right-click event, which the handler may cancel or inspect */
	public PlayerInteractEvent getEvent() {
		return event;
	}
}

