package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.modules;

import com.google.gson.JsonObject;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.map.module.MapModule;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.TimerTrigger;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger.Trigger;
import net.novauniverse.yggdrasil.module.modules.loottable.LootTableManager;
import net.novauniverse.yggdrasil.module.modules.loottable.wrapper.WrappedLootTable;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.utils.InventoryUtils;
import net.novauniverse.yggdrasil.utils.JsonUtils;
import net.novauniverse.yggdrasil.utils.WorldIntVector3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ChestLootMapModule extends MapModule implements Listener {
    private static final long MILLISECONDS_PER_SECOND = 1_000L;
    private static final Sound REFILL_PLING = Sound.sound(Key.key("block.note_block.pling"), Sound.Source.BLOCK, 0.8F, 1.2F);
    private static final Sound ENDER_CHEST_OPEN_SOUND = Sound.sound(Key.key("block.ender_chest.open"), Sound.Source.BLOCK, 1.0F, 1.0F);
    private static final String REFILL_TRIGGER_ID = "chest_loot_refill";
    public static final Material[] CHEST_MATERIALS = { Material.CHEST, Material.TRAPPED_CHEST };
    public static final Material[] COPPER_CHEST_MATERIALS = {
            Material.COPPER_CHEST,
            Material.EXPOSED_COPPER_CHEST,
            Material.OXIDIZED_COPPER_CHEST,
            Material.WEATHERED_COPPER_CHEST,
            Material.WAXED_COPPER_CHEST,
            Material.WAXED_EXPOSED_COPPER_CHEST,
            Material.WAXED_OXIDIZED_COPPER_CHEST,
            Material.WAXED_WEATHERED_COPPER_CHEST,
    };
    public static final Material[] ENDER_CHEST_MATERIALS = { Material.ENDER_CHEST };

    private final List<WorldIntVector3> filledLocations = new ArrayList<>();
    private final Map<UUID, Inventory> virtualEnderChests = new HashMap<>();
    private @Nullable WrappedLootTable chestLootTable = null;
    private @Nullable WrappedLootTable copperChestLootTable = null;
    private @Nullable WrappedLootTable enderChestLootTable = null;
    private final Trigger trigger;
    private final @Nullable Long minRefillTime;
    private final @Nullable Long maxRefillTime;


    public ChestLootMapModule(Game game, JsonObject configuration) {
        super(game, configuration);
        Objects.requireNonNull(configuration, "configuration");
        Yggdrasil yggdrasil = Yggdrasil.getInstance();
        LootTableManager lootTableManager = yggdrasil == null
                ? null : yggdrasil.getModuleManager().getModule(LootTableManager.class);

        chestLootTable = resolveLootTable(lootTableManager, JsonUtils.optionalString(configuration, "chest"), "chest");
        copperChestLootTable = resolveLootTable(
                lootTableManager, JsonUtils.optionalString(configuration, "copper_chest"), "copper_chest");
        enderChestLootTable = resolveLootTable(
                lootTableManager, JsonUtils.optionalString(configuration, "ender_chest"), "ender_chest");

        minRefillTime = JsonUtils.optionalLong(configuration, "min_refill_time");
        maxRefillTime = JsonUtils.optionalLong(configuration, "max_refill_time");
        if (maxRefillTime != null && minRefillTime == null) {
            throw new IllegalArgumentException("'min_refill_time' must be set when 'max_refill_time' is configured.");
        }
        if (minRefillTime != null && minRefillTime <= 0) {
            throw new IllegalArgumentException("'min_refill_time' must be greater than zero.");
        }
        if (maxRefillTime != null && (maxRefillTime <= 0 || maxRefillTime < minRefillTime)) {
            throw new IllegalArgumentException("'max_refill_time' must be positive and no less than 'min_refill_time'.");
        }
        if ((minRefillTime != null && minRefillTime > Long.MAX_VALUE / MILLISECONDS_PER_SECOND)
                || (maxRefillTime != null && maxRefillTime > Long.MAX_VALUE / MILLISECONDS_PER_SECOND)) {
            throw new IllegalArgumentException("Refill times in seconds are too large to convert to milliseconds.");
        }

        if (minRefillTime == null) {
            trigger = new Trigger(REFILL_TRIGGER_ID, this::refill);
        } else {
            trigger = new TimerTrigger(REFILL_TRIGGER_ID, game.getPlugin(), getNextRefillTimeMilliseconds(),
                    TimeMode.Milliseconds, this::onTimedRefill);
        }
        game.addTrigger(trigger);
    }

    @Override
    public void onStart() {
        if (trigger instanceof TimerTrigger) {
            trigger.start();
        }
    }

    @Override
    public void onEnd(String reason) {
        trigger.stop();
    }

    private void onTimedRefill() {
        refill();
        if (getGame().isRunning() && trigger instanceof TimerTrigger timerTrigger) {
            timerTrigger.setTime(getNextRefillTimeMilliseconds());
            timerTrigger.start();
        }
    }

    private long getNextRefillTimeMilliseconds() {
        Long minimum = minRefillTime;
        if (minimum == null) {
            throw new IllegalStateException("Refill timing was not configured.");
        }
        Long maximum = maxRefillTime;
        long seconds;
        if (maximum == null || minimum.equals(maximum)) {
            seconds = minimum;
        } else {
            long range = maximum - minimum + 1;
            seconds = minimum + getGame().getRandom().nextLong(range);
        }
        return Math.multiplyExact(seconds, MILLISECONDS_PER_SECOND);
    }

    private @Nullable WrappedLootTable resolveLootTable(
            @Nullable LootTableManager manager, @Nullable String tableName, String configField) {
        if (tableName == null) {
            return null;
        }
        tableName = tableName.trim();
        if (tableName.isEmpty()) {
            throw new IllegalArgumentException("'" + configField + "' cannot be blank.");
        }
        if (manager == null) {
            getGame().getGameEngineLogger().error("Could not load chest loot table '" + tableName
                    + "' from '" + configField + "': LootTableManager is unavailable.");
            return null;
        }
        WrappedLootTable lootTable = manager.getLootTable(tableName);
        if (lootTable == null) {
            getGame().getGameEngineLogger().error("Could not find chest loot table '" + tableName
                    + "' configured in '" + configField + "'.");
        }
        return lootTable;
    }

    public @Nullable WrappedLootTable getChestLootTable() {
        return chestLootTable;
    }

    public @Nullable WrappedLootTable getCopperChestLootTable() {
        return copperChestLootTable;
    }

    public @Nullable WrappedLootTable getEnderChestLootTable() {
        return enderChestLootTable;
    }

    public void setChestLootTable(@Nullable WrappedLootTable chestLootTable) {
        this.chestLootTable = chestLootTable;
    }

    public void setCopperChestLootTable(@Nullable WrappedLootTable copperChestLootTable) {
        this.copperChestLootTable = copperChestLootTable;
    }

    public void setEnderChestLootTable(@Nullable WrappedLootTable enderChestLootTable) {
        this.enderChestLootTable = enderChestLootTable;
    }

    public Trigger getTrigger() {
        return trigger;
    }

    public void refill() {
        Bukkit.getServer().broadcast(Component.text("✦ ", NamedTextColor.GOLD).append(Component.text("Chest loot has been refilled!", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD)));
        Bukkit.getOnlinePlayers().forEach(player -> player.playSound(REFILL_PLING));
        virtualEnderChests.clear();
        filledLocations.clear();
    }

    @EventHandler()
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();

        if(block == null || event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        ChestType type = ChestType.fromMaterial(block.getType());

        if(type == ChestType.NONE) {
            return;
        }

        if (type.isPhysical()) {
            fillChest(block, player);
            return;
        }

        if(type == ChestType.ENDER && enderChestLootTable != null) {
            event.setCancelled(true); // Cancel the default ender chest opening behavior

            Inventory inventory = virtualEnderChests.get(player.getUniqueId());
            if(inventory == null) {
                inventory = Bukkit.getServer().createInventory(null, 3 * 9, Component.text("Ender Chest"));
                virtualEnderChests.put(player.getUniqueId(), inventory);
                List<ItemStack> loot = enderChestLootTable.generate(player);
                loot.forEach(inventory::addItem);
                InventoryUtils.shuffleInventory(inventory);
            }
            player.playSound(ENDER_CHEST_OPEN_SOUND);
            player.openInventory(inventory);
        }
    }

    private void fillChest(Block block, Player player) {
        ChestType type = ChestType.fromMaterial(block.getType());
        if(!type.isPhysical()) {
            return;
        }

        WorldIntVector3 vector = new WorldIntVector3(block.getLocation());
        if (filledLocations.contains(vector)) {
            return;
        }

        WrappedLootTable lootTable = type == ChestType.NORMAL ? chestLootTable : copperChestLootTable;
        BlockState state = block.getState();
        if (lootTable == null || !(state instanceof Container container)) {
            return;
        }

        Inventory inventory = container.getInventory();
        inventory.clear();
        List<ItemStack> loot = lootTable.generate(player);
        loot.forEach(inventory::addItem);
        InventoryUtils.shuffleInventory(inventory);
        filledLocations.add(vector);

        if (inventory.getHolder() instanceof DoubleChest doubleChest) {
            markChestHalfFilled(doubleChest.getLeftSide());
            markChestHalfFilled(doubleChest.getRightSide());
        }
    }

    private void markChestHalfFilled(org.bukkit.inventory.InventoryHolder holder) {
        if (holder instanceof BlockState chestState && ChestType.fromMaterial(chestState.getType()).isPhysical()) {
            filledLocations.add(new WorldIntVector3(chestState.getLocation()));
        }
    }
}

enum ChestType {
    NORMAL,
    COPPER,
    ENDER,
    NONE;

    public static ChestType fromMaterial(Material material) {
        for (int i = 0; i < ChestLootMapModule.CHEST_MATERIALS.length; i++) {
            if (material == ChestLootMapModule.CHEST_MATERIALS[i]) {
                return NORMAL;
            }
        }

        for (int i = 0; i < ChestLootMapModule.ENDER_CHEST_MATERIALS.length; i++) {
            if (material == ChestLootMapModule.ENDER_CHEST_MATERIALS[i]) {
                return ENDER;
            }
        }

        for (int i = 0; i < ChestLootMapModule.COPPER_CHEST_MATERIALS.length; i++) {
            if (material == ChestLootMapModule.COPPER_CHEST_MATERIALS[i]) {
                return COPPER;
            }
        }

        return NONE;
    }

    public boolean isPhysical() {
        return this == NORMAL || this == COPPER;
    }
}