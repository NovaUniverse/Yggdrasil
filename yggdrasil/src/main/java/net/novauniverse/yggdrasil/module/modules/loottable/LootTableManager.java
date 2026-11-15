package net.novauniverse.yggdrasil.module.modules.loottable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import net.novauniverse.yggdrasil.module.modules.loottable.wrapper.WrappedNativeLootTable;
import net.novauniverse.yggdrasil.module.modules.loottable.wrapper.WrappedLootTable;
import net.novauniverse.yggdrasil.utils.JsonUtils;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.loot.LootTable;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

public class LootTableManager extends YggdrasilModule implements Listener {
    private Random random;
    private final List<WrappedLootTable> lootTables = new ArrayList<WrappedLootTable>();

    public LootTableManager() {
        super("loot_table_manager");
        random = new Random();
    }

    public void clear() {
        lootTables.clear();
    }

    public List<WrappedLootTable> getLootTables() {
        return lootTables;
    }

    public @Nullable WrappedLootTable getLootTable(String name) {
        return lootTables.stream().filter(lootTable -> lootTable.getName().equals(name)).findFirst().orElse(null);
    }

    public Optional<WrappedLootTable> getLootTableOptional(String name) {
        return lootTables.stream().filter(lootTable -> lootTable.getName().equals(name)).findFirst();
    }

    public @Nullable WrappedLootTable getLootTable(Plugin owner, String name) {
        return lootTables.stream().filter(lootTable -> lootTable.getName().equals(name) && lootTable.getOwner().equals(owner)).findFirst().orElse(null);
    }

    public Optional<WrappedLootTable> getLootTableOptional(Plugin owner, String name) {
        return lootTables.stream().filter(lootTable -> lootTable.getName().equals(name) && lootTable.getOwner().equals(owner)).findFirst();
    }

    public WrappedLootTable loadFromFile(File file, Plugin owner) throws IOException {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(owner, "owner");

        Path path = file.toPath();
        if (!Files.isRegularFile(path)) {
            throw new IOException("Loot table file does not exist or is not a regular file: " + path);
        }
        String fileName = path.getFileName().toString();
        if (!fileName.endsWith(".json") || fileName.length() == ".json".length()) {
            throw new IOException("Loot table file must have a non-empty .json filename: " + path);
        }

        String name = fileName.substring(0, fileName.length() - ".json".length());
        String json = Files.readString(path);
        validateNativeFormat(json, path, owner);
        NamespacedKey key;
        try {
            key = new NamespacedKey(owner, name.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid loot table filename: " + path, exception);
        }
        Yggdrasil yggdrasil = Yggdrasil.getInstance();
        if (yggdrasil == null) {
            throw new IllegalStateException("Yggdrasil must be enabled before loading loot tables.");
        }
        LootTable nativeTable = yggdrasil.getNmsMapper().loadLootTable(key, json);
        WrappedLootTable wrapped = new WrappedNativeLootTable(this, owner, name, nativeTable);
        lootTables.removeIf(existing -> existing.getOwner().equals(owner) && existing.getName().equals(name));
        lootTables.add(wrapped);
        Yggdrasil pluginInstance = Yggdrasil.getInstance();
        if (pluginInstance != null) {
            pluginInstance.getYggdrasilLogger().trace("LootTable", "Added loot table '" + name
                    + "' owned by plugin '" + owner.getName() + "'.");
        }
        return wrapped;
    }

    private static void validateNativeFormat(String json, Path path, Plugin owner) throws IOException {
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (JsonParseException exception) {
            throw new IOException("Invalid loot table JSON in " + path + ".", exception);
        }

        try {
            JsonObject object = JsonUtils.requiredObject(root, "root");
            JsonUtils.requiredString(object, "type");
            JsonUtils.requiredArray(object, "pools");
            return;
        } catch (IllegalArgumentException exception) {
            String message = "Unknown format for loot table file " + path
                    + ". Expected a string 'type' and array 'pools'.";
            owner.getLogger().severe(message);
            throw new IOException(message, exception);
        }
    }

    /** Removes every loot table registered by a plugin as it is disabled. */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        Plugin disabledPlugin = event.getPlugin();
        lootTables.removeIf(lootTable -> lootTable.getOwner() == disabledPlugin);
    }

    @Override
    public void onDisable() {
        lootTables.clear();
    }

    public List<WrappedLootTable> loadFromFolder(File folder, Plugin owner) {
        return loadFromFolder(folder, owner, true);
    }

    public List<WrappedLootTable> loadFromFolder(File folder, Plugin owner, boolean recursive) {
        Objects.requireNonNull(folder, "folder");
        Objects.requireNonNull(owner, "owner");
        Path folderPath = folder.toPath();
        if (!Files.isDirectory(folderPath)) {
            return List.of();
        }

        List<Path> files;
        try (Stream<Path> paths = recursive ? Files.walk(folderPath) : Files.list(folderPath)) {
            files = paths
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted(Comparator.comparing(path -> folderPath.relativize(path).toString()))
                    .toList();
        } catch (IOException exception) {
            owner.getLogger().warning("Could not scan loot table folder " + folderPath + ": " + exception.getMessage());
            return List.of();
        }

        List<WrappedLootTable> loaded = new ArrayList<>();
        for (Path path : files) {
            try {
                loaded.add(loadFromFile(path.toFile(), owner));
            } catch (IOException | RuntimeException exception) {
                owner.getLogger().warning("Skipping loot table file " + path + ": " + exception.getMessage());
            }
        }
        return loaded;
    }

    public Random getRandom() {
        return random;
    }

    public void setRandom(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }
}
