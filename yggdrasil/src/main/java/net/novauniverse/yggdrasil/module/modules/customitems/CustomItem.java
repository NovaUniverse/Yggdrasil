package net.novauniverse.yggdrasil.module.modules.customitems;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Definition of a registered custom item. Implementations should keep per-stack state on the item stack,
 * rather than in fields on this definition.
 */
public abstract class CustomItem {
    private final NamespacedKey id;
    private final boolean consumeOnUse;

    /**
     * Creates a reusable custom item definition.
     *
     * @param id stable, namespaced identifier for this item
     * @param consumeOnUse whether a successful right-click use consumes one item
     */
    protected CustomItem(NamespacedKey id, boolean consumeOnUse) {
        this.id = Objects.requireNonNull(id, "id");
        this.consumeOnUse = consumeOnUse;
    }

    /**
     * Returns this definition's stable identifier.
     *
     * @return custom item identifier
     */
    public final NamespacedKey getId() {
        return id;
    }

    /**
     * Returns whether one item is consumed after a successful use.
     *
     * @return {@code true} when successful uses consume one item
     */
    public final boolean consumesOnUse() {
        return consumeOnUse;
    }

    /**
     * Creates the base stack for this item. The manager adds its persistent identity marker to a clone.
     *
     * @return base item stack
     */
    public abstract ItemStack createItemStack();

    /**
     * Handles a right-click use. Return {@link CustomItemUseResult#USED} only if the action succeeded.
     *
     * @param context player, hand, stack, and interaction event for this use
     * @return whether the item was successfully used
     */
    public CustomItemUseResult onUse(CustomItemUseContext context) {
        return CustomItemUseResult.NOT_USED;
    }
}
