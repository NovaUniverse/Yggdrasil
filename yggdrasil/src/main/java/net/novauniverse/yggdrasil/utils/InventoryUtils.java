package net.novauniverse.yggdrasil.utils;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/** Utility methods for Bukkit inventories. */
public final class InventoryUtils {
    private InventoryUtils() {
    }

    /**
     * Randomizes the positions of all contents in an inventory without changing or dropping any items.
     * Empty slots are shuffled along with occupied slots, so a partially filled inventory remains equally
     * filled and a single item is placed in a uniformly random slot.
     *
     * @param inventory inventory whose contents should be shuffled
     * @throws NullPointerException if {@code inventory} is {@code null}
     */
    public static void shuffleInventory(Inventory inventory) {
        Inventory target = Objects.requireNonNull(inventory, "inventory");
        ItemStack[] contents = target.getContents();
        for (int index = contents.length - 1; index > 0; index--) {
            int swapIndex = ThreadLocalRandom.current().nextInt(index + 1);
            ItemStack item = contents[index];
            contents[index] = contents[swapIndex];
            contents[swapIndex] = item;
        }
        target.setContents(contents);
    }
}

