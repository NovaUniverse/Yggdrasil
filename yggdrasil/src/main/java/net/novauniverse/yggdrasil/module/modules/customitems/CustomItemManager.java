package net.novauniverse.yggdrasil.module.modules.customitems;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;

/** Registry and interaction dispatcher for class-based custom items. */
public final class CustomItemManager extends YggdrasilModule implements Listener {
	private final Map<NamespacedKey, RegisteredItem> items = new LinkedHashMap<>();
	private NamespacedKey identityKey;

	/** Creates the custom item manager module. */
	public CustomItemManager() {
		super("customitems");
	}

	@Override
	public void onLoad() {
		identityKey = new NamespacedKey(getPlugin(), "custom_item_id");
	}

	/**
	 * Registers an item definition. IDs must be unique within this manager.
	 *
	 * @param owner plugin that owns the definition
	 * @param item item definition
	 * @return the registered definition
	 */
	public CustomItem registerItem(Plugin owner, CustomItem item) {
		Objects.requireNonNull(owner, "owner");
		Objects.requireNonNull(item, "item");
		ensureMainThread();
		if (!owner.isEnabled()) {
			throw new IllegalStateException("Cannot register a custom item for a disabled plugin: " + owner.getName());
		}
		if (identityKey == null) {
			throw new IllegalStateException("CustomItemManager is not loaded.");
		}
		if (items.putIfAbsent(item.getId(), new RegisteredItem(owner, item)) != null) {
			throw new IllegalArgumentException("A custom item is already registered with ID " + item.getId() + ".");
		}
		return item;
	}

	/**
	 * Unregisters an item definition. Existing stacks retain their PDC marker but no longer resolve.
	 *
	 * @param id item identifier
	 * @return the removed definition, or {@code null} if it was not registered
	 */
	public CustomItem unregisterItem(NamespacedKey id) {
		ensureMainThread();
		RegisteredItem removed = items.remove(Objects.requireNonNull(id, "id"));
		return removed == null ? null : removed.item;
	}

	/**
	 * Looks up a registered item definition.
	 *
	 * @param id item identifier
	 * @return definition, or {@code null} when it is not registered
	 */
	public CustomItem getItem(NamespacedKey id) {
		ensureMainThread();
		RegisteredItem registered = items.get(Objects.requireNonNull(id, "id"));
		return registered == null ? null : registered.item;
	}

	/**
	 * Creates a tagged stack from a registered definition.
	 *
	 * @param id item identifier
	 * @return new custom item stack
	 */
	public ItemStack createItemStack(NamespacedKey id) {
		ensureMainThread();
		CustomItem item = requireItem(id);
		ItemStack stack = Objects.requireNonNull(item.createItemStack(), "CustomItem.createItemStack() returned null").clone();
		if (stack.getType().isAir()) {
			throw new IllegalStateException("Custom item " + id + " cannot use an air stack.");
		}
		if (!stack.editMeta(meta -> meta.getPersistentDataContainer()
				.set(requireIdentityKey(), PersistentDataType.STRING, id.toString()))) {
			throw new IllegalStateException("Custom item " + id + " does not support item metadata.");
		}
		return stack;
	}

	/**
	 * Creates a tagged stack with the requested amount.
	 *
	 * @param id item identifier
	 * @param amount positive item count
	 * @return new custom item stack
	 */
	public ItemStack createItemStack(NamespacedKey id, int amount) {
		if (amount < 1) {
			throw new IllegalArgumentException("Item amount must be positive: " + amount);
		}
		ItemStack stack = createItemStack(id);
		stack.setAmount(amount);
		return stack;
	}

	/**
	 * Adds the requested amount of a custom item to a player's inventory.
	 *
	 * @param player recipient
	 * @param id item identifier
	 * @param amount positive item count
	 * @return inventory leftovers, empty when all items fit
	 */
	public Map<Integer, ItemStack> giveItem(Player player, NamespacedKey id, int amount) {
		Objects.requireNonNull(player, "player");
		ensureMainThread();
		return Map.copyOf(player.getInventory().addItem(createItemStack(id, amount)));
	}

	/**
	 * Resolves a stack to its registered custom item definition.
	 *
	 * @param stack item stack to inspect
	 * @return definition, or {@code null} if the stack is not a registered custom item
	 */
	public CustomItem getCustomItem(ItemStack stack) {
		ensureMainThread();
		if (stack == null || stack.getType().isAir() || identityKey == null) {
			return null;
		}
		String id = stack.getItemMeta().getPersistentDataContainer().get(identityKey, PersistentDataType.STRING);
		if (id == null) {
			return null;
		}
		NamespacedKey key = NamespacedKey.fromString(id);
		RegisteredItem registered = key == null ? null : items.get(key);
		return registered == null ? null : registered.item;
	}

	/** Removes item definitions owned by a plugin as it is disabled. */
	@EventHandler
	public void onPluginDisable(PluginDisableEvent event) {
		items.values().removeIf(registered -> registered.owner == event.getPlugin());
	}

	/**
	 * Handles custom item use from either hand after other listeners at normal and lower priorities.
	 *
	 * @param event player interaction event
	 */
	@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
	public void onPlayerInteract(PlayerInteractEvent event) {
		Action action = event.getAction();
		if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
			return;
		}
		EquipmentSlot hand = event.getHand();
		if (hand == null) {
			return;
		}
		ItemStack held = getHeldItem(event.getPlayer(), hand);
		CustomItem item = getCustomItem(held);
		if (item == null) {
			return;
		}

		ItemStack original = held.clone();
		CustomItemUseResult result;
		try {
			result = Objects.requireNonNull(item.onUse(
					new CustomItemUseContext(event.getPlayer(), hand, original, event)),
					"CustomItem.onUse() returned null");
		} catch (RuntimeException exception) {
			getPlugin().getLogger().log(Level.SEVERE, "Custom item " + item.getId() + " failed during use.", exception);
			return;
		}

		if (result != CustomItemUseResult.USED || isCancelled(event)) {
			return;
		}
		event.setUseItemInHand(Event.Result.DENY);
		if (!item.consumesOnUse()) {
			return;
		}

		ItemStack current = getHeldItem(event.getPlayer(), hand);
		if (current == null || !current.isSimilar(original)) {
			return;
		}
		if (current.getAmount() <= 1) {
			clearHeldItem(event.getPlayer(), hand);
		} else {
			current.setAmount(current.getAmount() - 1);
		}
	}

	private CustomItem requireItem(NamespacedKey id) {
		RegisteredItem registered = items.get(Objects.requireNonNull(id, "id"));
		if (registered == null) {
			throw new IllegalArgumentException("No custom item is registered with ID " + id + ".");
		}
		return registered.item;
	}

	private NamespacedKey requireIdentityKey() {
		if (identityKey == null) {
			throw new IllegalStateException("CustomItemManager is not loaded.");
		}
		return identityKey;
	}

	private void ensureMainThread() {
		if (!getPlugin().getServer().isPrimaryThread()) {
			throw new IllegalStateException("Custom item operations must run on the server's main thread.");
		}
	}

	private static ItemStack getHeldItem(Player player, EquipmentSlot hand) {
		return hand == EquipmentSlot.HAND ? player.getInventory().getItemInMainHand()
				: player.getInventory().getItemInOffHand();
	}

	private static boolean isCancelled(PlayerInteractEvent event) {
		return event.useInteractedBlock() == Event.Result.DENY
				&& event.useItemInHand() == Event.Result.DENY;
	}

	private static void clearHeldItem(Player player, EquipmentSlot hand) {
		if (hand == EquipmentSlot.HAND) {
			player.getInventory().setItemInMainHand(null);
		} else {
			player.getInventory().setItemInOffHand(null);
		}
	}

	private record RegisteredItem(Plugin owner, CustomItem item) {
	}
}



