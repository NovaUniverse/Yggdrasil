package net.novauniverse.yggdrasil.module.modules.loottable.wrapper;

import net.novauniverse.yggdrasil.module.modules.loottable.LootTableManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class WrappedNativeLootTable extends WrappedLootTable {
    private final LootTable lootTable;

    public WrappedNativeLootTable(LootTableManager lootTableManager, Plugin owner, String name, LootTable lootTable) {
        super(lootTableManager, owner, name);
        this.lootTable = Objects.requireNonNull(lootTable, "lootTable");
    }

    @Override
    public List<ItemStack> generate(@Nullable Player player) {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Loot must be generated on the server's main thread.");
        }

        Location location;
        LootContext.Builder context;
        if (player != null) {
            location = player.getLocation();
            AttributeInstance luck = player.getAttribute(Attribute.LUCK);
            context = new LootContext.Builder(location)
                    .luck(luck == null ? 0.0F : (float) luck.getValue())
                    .killer(player);
        } else {
            if (Bukkit.getWorlds().isEmpty()) {
                throw new IllegalStateException("Cannot generate loot without a loaded world.");
            }
            location = Bukkit.getWorlds().getFirst().getSpawnLocation();
            context = new LootContext.Builder(location);
        }
        return new ArrayList<>(lootTable.populateLoot(this.lootTableManager.getRandom(), context.build()));
    }
}
