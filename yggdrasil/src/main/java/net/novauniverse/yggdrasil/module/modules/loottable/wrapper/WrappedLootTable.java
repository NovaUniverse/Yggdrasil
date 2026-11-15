package net.novauniverse.yggdrasil.module.modules.loottable.wrapper;

import net.novauniverse.yggdrasil.module.modules.loottable.LootTableManager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class WrappedLootTable {
    protected final LootTableManager lootTableManager;
    private final Plugin owner;
    private final String name;

    public WrappedLootTable(LootTableManager lootTableManager, Plugin owner, String name) {
        this.lootTableManager = lootTableManager;
        this.owner = owner;
        this.name = name;
    }

    public final Plugin getOwner() {
        return owner;
    }

    public final String getName() {
        return name;
    }

    public abstract List<ItemStack> generate(@Nullable Player player);

    public List<ItemStack> generate() {
        return generate(null);
    }
}
