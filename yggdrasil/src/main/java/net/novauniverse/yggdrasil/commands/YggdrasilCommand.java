package net.novauniverse.yggdrasil.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import net.novauniverse.yggdrasil.logging.LogLevel;
import net.novauniverse.yggdrasil.logging.LoggerManager;
import net.novauniverse.yggdrasil.module.ModuleManager;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import net.novauniverse.yggdrasil.module.modules.loottable.LootTableManager;
import net.novauniverse.yggdrasil.module.modules.loottable.wrapper.WrappedLootTable;
import net.novauniverse.yggdrasil.module.modules.multiverse.ManagedWorld;
import net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionDefault;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Registers administrative commands for worlds, logging, and Yggdrasil modules. */
@Command(value = "yggdrasil", description = "Yggdrasil framework commands")
public final class YggdrasilCommand {
    private static final String LEVEL_PERMISSION = "yggdrasil.command.yggdrasil.logger.level";
    private static final long MAX_EXPORT_BYTES = 1L << 30;
    private static final int MAX_EXPORT_ENTRIES = 100_000;
    private static final String TEMPORARY_WORLD_MARKER = ".yggdrasil-managed-temporary";

    private final Yggdrasil plugin;
    private final LoggerManager loggerManager;
    private final ModuleManager moduleManager;

    /**
     * Creates the built-in command handler using the plugin's service managers.
     *
     * @param plugin Yggdrasil plugin instance
     * @param loggerManager logger service used by logging commands
     * @param moduleManager module service used by module commands
     */
    public YggdrasilCommand(Yggdrasil plugin, LoggerManager loggerManager, ModuleManager moduleManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.loggerManager = Objects.requireNonNull(loggerManager, "loggerManager");
        this.moduleManager = Objects.requireNonNull(moduleManager, "moduleManager");
    }

    @Subcommand(value = "world teleport", permission = "yggdrasil.command.yggdrasil.world", permissionDescription = "Teleport between worlds", permissionDefault = PermissionDefault.OP)
    public void worldCommand(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil world <world>", NamedTextColor.YELLOW));
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by a player.", NamedTextColor.RED));
            return;
        }
        String worldName = args[0];
        if (player.getServer().getWorld(worldName) == null) {
            sender.sendMessage(Component.text("World " + worldName + " does not exist.", NamedTextColor.RED));
            return;
        }
        player.teleport(player.getServer().getWorld(worldName).getSpawnLocation());
        sender.sendMessage(Component.text("Teleported to world " + worldName + ".", NamedTextColor.GREEN));
    }

    @TabComplete(value = "world teleport", argument = 0)
    public List<String> completeWorlds(CommandSender sender, String[] args) {
        return sender.getServer().getWorlds().stream()
                .map(WorldInfo::getName)
                .toList();
    }

    @Subcommand(value = "world export", permission = "yggdrasil.command.yggdrasil.export",
            description = "Export a world dimension as a ZIP template",
            permissionDescription = "Export a world dimension to a ZIP file",
            permissionDefault = PermissionDefault.OP)
    public void exportWorld(CommandSender sender, String[] args) {
        if (args.length < 1 || args.length > 2
                || (args.length == 2 && !args[1].equalsIgnoreCase("overwrite"))) {
            sender.sendMessage(Component.text("Usage: /yggdrasil world export <world> [overwrite]", NamedTextColor.YELLOW));
            return;
        }
        boolean overwrite = args.length == 2;

        String worldName = args[0];
        World world = Bukkit.getWorld(worldName);
        Path worldPath;
        String exportName;
        if (world != null) {
            try {
                world.save();
            } catch (RuntimeException exception) {
                sender.sendMessage(Component.text("Could not save world " + worldName + " before export: "
                        + exception.getMessage(), NamedTextColor.RED));
                return;
            }
            worldPath = world.getWorldPath();
            exportName = world.getName();
        } else {
            MultiverseManager multiverseManager = moduleManager.getModule(MultiverseManager.class);
            ManagedWorld managedWorld = multiverseManager == null
                    ? null : multiverseManager.getManagedWorld(worldName).orElse(null);
            if (managedWorld == null || managedWorld.getWorldPath().isEmpty()) {
                sender.sendMessage(Component.text("World " + worldName
                        + " is not loaded or managed by Yggdrasil.", NamedTextColor.RED));
                return;
            }
            worldPath = managedWorld.getWorldPath().orElseThrow();
            exportName = managedWorld.getName();
        }

        if (exportName.isBlank() || exportName.equals(".") || exportName.equals("..")
                || exportName.contains("/") || exportName.contains("\\") || exportName.contains(":")
                || exportName.chars().anyMatch(Character::isISOControl)) {
            sender.sendMessage(Component.text("World name cannot be used as a safe ZIP filename.", NamedTextColor.RED));
            return;
        }
        Path serverRoot = Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize();
        Path destination = serverRoot.resolve(exportName + ".zip").normalize();
        if (!serverRoot.equals(destination.getParent())) {
            sender.sendMessage(Component.text("Could not determine a safe export destination.", NamedTextColor.RED));
            return;
        }
        if (!overwrite && Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
            sender.sendMessage(Component.text("Export file already exists: " + destination.getFileName(),
                    NamedTextColor.RED).append(Component.text(" Use 'overwrite' to replace it.", NamedTextColor.YELLOW)));
            return;
        }

        Path exportSource = worldPath.toAbsolutePath().normalize();
        sender.sendMessage(Component.text("Checking and exporting " + worldName + "...", NamedTextColor.YELLOW));
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> exportWorldAsync(sender, exportSource, destination,
                serverRoot, worldName, overwrite));
    }

    @TabComplete(value = "world export", argument = 0)
    public List<String> completeExportWorlds(CommandSender sender, String[] args) {
        var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        sender.getServer().getWorlds().stream().map(WorldInfo::getName).forEach(names::add);
        MultiverseManager multiverseManager = moduleManager.getModule(MultiverseManager.class);
        if (multiverseManager != null) {
            multiverseManager.getManagedWorlds().stream().map(ManagedWorld::getName).forEach(names::add);
        }
        return List.copyOf(names);
    }

    private void exportWorldAsync(CommandSender sender, Path source, Path destination, Path serverRoot, String worldName,
                                  boolean overwrite) {
        Path temporaryArchive = null;
        try {
            ExportPlan plan = inspectWorldForExport(source);
            if (!overwrite && Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Export file already exists: " + destination.getFileName());
            }
            temporaryArchive = serverRoot.resolve("." + destination.getFileName() + "."
                    + UUID.randomUUID() + ".tmp");
            writeWorldZip(plan, source, temporaryArchive);
            if (overwrite) {
                Files.move(temporaryArchive, destination, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temporaryArchive, destination);
            }
            temporaryArchive = null;
            sendExportMessage(sender, Component.text("Exported " + worldName + " to "
                    + destination.getFileName() + " (" + formatBytes(plan.totalBytes()) + ").", NamedTextColor.GREEN));
        } catch (IOException | RuntimeException exception) {
            sendExportMessage(sender, Component.text("Could not export " + worldName + ": "
                    + exception.getMessage(), NamedTextColor.RED));
            plugin.getLogger().warning("World export failed for " + worldName + ": " + exception);
        } finally {
            if (temporaryArchive != null) {
                try {
                    Files.deleteIfExists(temporaryArchive);
                } catch (IOException exception) {
                    plugin.getLogger().warning("Could not remove incomplete world export " + temporaryArchive + ".");
                }
            }
        }
    }

    private static ExportPlan inspectWorldForExport(Path source) throws IOException {
        if (Files.isSymbolicLink(source) || !Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("World storage path is missing or is not a real directory.");
        }
        if (!Files.isDirectory(source.resolve("region"), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("World storage does not contain a region/ directory and cannot be imported as a template.");
        }

        List<Path> directories = new ArrayList<>();
        List<ExportFile> files = new ArrayList<>();
        long totalBytes = 0L;
        int entryCount = 0;
        try (var paths = Files.walk(source)) {
            var iterator = paths.iterator();
            while (iterator.hasNext()) {
                Path path = iterator.next();
                if (++entryCount > MAX_EXPORT_ENTRIES) {
                    throw new IOException("World has more than " + MAX_EXPORT_ENTRIES + " filesystem entries; export refused.");
                }
                if (Files.isSymbolicLink(path)) {
                    throw new IOException("World storage contains a symbolic link: " + source.relativize(path));
                }
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                    if (!path.equals(source)) {
                        directories.add(path);
                    }
                    continue;
                }
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                Path relativePath = source.relativize(path).normalize();
                if (relativePath.getNameCount() == 1 && (relativePath.toString().equals("session.lock")
                        || relativePath.toString().equals(TEMPORARY_WORLD_MARKER))) {
                    continue;
                }
                long fileSize = Files.size(path);
                if (fileSize > MAX_EXPORT_BYTES - totalBytes) {
                    throw new IOException("World exceeds the 1 GiB uncompressed export limit.");
                }
                totalBytes += fileSize;
                files.add(new ExportFile(path, fileSize));
            }
        }
        directories.sort(Comparator.comparing(path -> source.relativize(path).toString()));
        files.sort(Comparator.comparing(file -> source.relativize(file.path()).toString()));
        return new ExportPlan(List.copyOf(directories), List.copyOf(files), totalBytes);
    }

    private static void writeWorldZip(ExportPlan plan, Path source, Path archive) throws IOException {
        try (OutputStream output = Files.newOutputStream(archive);
             ZipOutputStream zip = new ZipOutputStream(output)) {
            byte[] buffer = new byte[8192];
            long writtenBytes = 0L;
              for (Path directory : plan.directories()) {
                if (Files.isSymbolicLink(directory)
                        || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("World directory changed or became a symbolic link during export: "
                            + source.relativize(directory));
                }
                    String entryName = zipEntryName(source, directory, true);
                  zip.putNextEntry(new ZipEntry(entryName));
                  zip.closeEntry();
              }
            for (ExportFile exportFile : plan.files()) {
                Path file = exportFile.path();
                if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("World file changed or became a symbolic link during export: "
                            + source.relativize(file));
                }
                if (Files.size(file) != exportFile.size()) {
                    throw new IOException("World file changed size during export: " + source.relativize(file));
                }
                String entryName = zipEntryName(source, file, false);
                zip.putNextEntry(new ZipEntry(entryName));
                long fileBytes = 0L;
                try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        if (read > MAX_EXPORT_BYTES - writtenBytes) {
                            throw new IOException("World exceeded the 1 GiB uncompressed export limit while exporting.");
                        }
                        zip.write(buffer, 0, read);
                        fileBytes += read;
                        writtenBytes += read;
                    }
                }
                if (fileBytes != exportFile.size()) {
                    throw new IOException("World file changed while being exported: " + source.relativize(file));
                }
                zip.closeEntry();
            }
        }
    }

    private static String zipEntryName(Path source, Path path, boolean directory) throws IOException {
        String entryName = source.relativize(path).toString().replace(path.getFileSystem().getSeparator(), "/");
        if (entryName.startsWith("/") || entryName.contains("\\") || entryName.matches("^[A-Za-z]:.*")) {
            throw new IOException("Unsafe world path cannot be represented in an importable ZIP: " + entryName);
        }
        Path relative = Path.of(entryName).normalize();
        if (relative.isAbsolute() || relative.startsWith("..")) {
            throw new IOException("Unsafe world path cannot be represented in an importable ZIP: " + entryName);
        }
        return directory ? entryName + "/" : entryName;
    }

    private void sendExportMessage(CommandSender sender, Component message) {
        if (!plugin.isEnabled()) {
            return;
        }
        try {
            Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(message));
        } catch (RuntimeException exception) {
            plugin.getLogger().fine("Could not send world export result to the original command sender.");
        }
    }

    private static String formatBytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024.0));
    }

    private record ExportFile(Path path, long size) {
    }

    private record ExportPlan(List<Path> directories, List<ExportFile> files, long totalBytes) {
    }

    @Subcommand(value = "logger set", permission = LEVEL_PERMISSION,
            permissionDescription = "Set the Yggdrasil log level", permissionDefault = PermissionDefault.OP)
    public void setLogLevel(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil logger set <LEVEL>", NamedTextColor.YELLOW));
            return;
        }

        LogLevel level;
        try {
            level = LogLevel.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Unknown log level. Choose: "
                    + String.join(", ", Arrays.stream(LogLevel.values()).map(Enum::name).toList()),
                    NamedTextColor.RED));
            return;
        }

        if (sender instanceof Player player) {
            loggerManager.setPlayerLevel(player, level);
            sender.sendMessage(Component.text("Your Yggdrasil log level is now " + level.name() + ".",
                    NamedTextColor.GREEN));
        } else if (sender instanceof ConsoleCommandSender) {
            try {
                loggerManager.setConsoleLevel(level);
                sender.sendMessage(Component.text("Yggdrasil console log level is now " + level.name() + ".",
                        NamedTextColor.GREEN));
            } catch (IllegalStateException exception) {
                sender.sendMessage(Component.text("Could not save logger.yml: " + exception.getMessage(),
                        NamedTextColor.RED));
            }
        } else {
            sender.sendMessage(Component.text("This command can only be used by a player or the console.",
                    NamedTextColor.RED));
        }
    }

    @TabComplete(value = "logger set", argument = 0)
    public List<String> completeLogLevel(CommandSender sender, String[] args) {
        return Arrays.stream(LogLevel.values()).map(Enum::name).toList();
    }

    @Subcommand(value = "module list", description = "List registered Yggdrasil modules")
    public void listModules(CommandSender sender, String[] args) {
        if (args.length != 0) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module list", NamedTextColor.YELLOW));
            return;
        }
        List<YggdrasilModule> modules = moduleManager.getModules();
        if (modules.isEmpty()) {
            sender.sendMessage(Component.text("No modules are registered.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("Registered modules:", NamedTextColor.GOLD));
        for (YggdrasilModule module : modules) {
            boolean enabled = isEnabled(module);
            sender.sendMessage(Component.text(" - " + module.getKey() + " ", NamedTextColor.GRAY)
                    .append(Component.text(enabled ? "enabled" : "disabled",
                            enabled ? NamedTextColor.GREEN : NamedTextColor.RED)));
        }
    }

    @Subcommand(value = "module enable", description = "Enable a registered Yggdrasil module")
    public void enableModule(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module enable <namespace>", NamedTextColor.YELLOW));
            return;
        }
        YggdrasilModule module = findModule(args[0]);
        if (module == null) {
            sender.sendMessage(Component.text("No registered module found with key " + args[0] + ".", NamedTextColor.RED));
            return;
        }
        if (isEnabled(module)) {
            sender.sendMessage(Component.text("Module " + module.getKey() + " is already enabled.", NamedTextColor.YELLOW));
            return;
        }
        try {
            moduleManager.enableModule(module.getKey().toString());
            sender.sendMessage(Component.text("Enabled module " + module.getKey() + ".", NamedTextColor.GREEN));
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text("Could not enable module " + module.getKey() + ": "
                    + exception.getMessage(), NamedTextColor.RED));
        }
    }

    @TabComplete(value = "module enable", argument = 0)
    public List<String> completeDisabledModules(CommandSender sender, String[] args) {
        return moduleManager.getModules().stream()
                .filter(module -> !isEnabled(module))
                .map(module -> module.getKey().toString())
                .toList();
    }

    @Subcommand(value = "module disable", description = "Disable a registered Yggdrasil module")
    public void disableModule(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module disable <namespace>", NamedTextColor.YELLOW));
            return;
        }
        YggdrasilModule module = findModule(args[0]);
        if (module == null) {
            sender.sendMessage(Component.text("No registered module found with key " + args[0] + ".", NamedTextColor.RED));
            return;
        }
        if (!isEnabled(module)) {
            sender.sendMessage(Component.text("Module " + module.getKey() + " is already disabled.", NamedTextColor.YELLOW));
            return;
        }
        try {
            moduleManager.disableModule(module.getKey().toString());
            sender.sendMessage(Component.text("Disabled module " + module.getKey() + ".", NamedTextColor.GREEN));
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text("Could not disable module " + module.getKey() + ": "
                    + exception.getMessage(), NamedTextColor.RED));
        }
    }

    @TabComplete(value = "module disable", argument = 0)
    public List<String> completeEnabledModules(CommandSender sender, String[] args) {
        return moduleManager.getModules().stream()
                .filter(this::isEnabled)
                .map(module -> module.getKey().toString())
                .toList();
    }

    @Subcommand(value = "loottable list", permission = "yggdrasil.command.yggdrasil.loottable.list",
            description = "List loaded loot tables", permissionDescription = "List loaded loot tables",
            permissionDefault = PermissionDefault.OP)
    public void listLootTables(CommandSender sender, String[] args) {
        if (args.length != 0) {
            sender.sendMessage(Component.text("Usage: /yggdrasil loottable list", NamedTextColor.YELLOW));
            return;
        }
        LootTableManager lootTableManager = getLootTableManager(sender);
        if (lootTableManager == null) {
            return;
        }
        List<WrappedLootTable> lootTables = lootTableManager.getLootTables().stream()
                .sorted(Comparator.comparing(WrappedLootTable::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(table -> table.getOwner().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (lootTables.isEmpty()) {
            sender.sendMessage(Component.text("No loot tables are loaded.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("Loaded loot tables (" + lootTables.size() + "):", NamedTextColor.GOLD));
        for (WrappedLootTable lootTable : lootTables) {
            sender.sendMessage(Component.text(" - " + lootTable.getName(), NamedTextColor.GRAY)
                    .append(Component.text(" (" + lootTable.getOwner().getName() + ")", NamedTextColor.DARK_GRAY)));
        }
    }

    @Subcommand(value = "loottable test", permission = "yggdrasil.command.yggdrasil.loottable.test",
            description = "Replace a player's inventory with generated loot-table contents",
            permissionDescription = "Test a loaded loot table", permissionDefault = PermissionDefault.OP)
    public void testLootTable(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil loottable test <id>", NamedTextColor.YELLOW));
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by a player.", NamedTextColor.RED));
            return;
        }
        LootTableManager lootTableManager = getLootTableManager(sender);
        if (lootTableManager == null) {
            return;
        }
        WrappedLootTable lootTable = lootTableManager.getLootTable(args[0]);
        if (lootTable == null) {
            sender.sendMessage(Component.text("No loot table is loaded with id '" + args[0] + "'.",
                    NamedTextColor.RED));
            return;
        }

        List<ItemStack> generatedLoot;
        try {
            generatedLoot = lootTable.generate(player);
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text("Could not generate loot from '" + lootTable.getName() + "': "
                    + exception.getMessage(), NamedTextColor.RED));
            plugin.getLogger().warning("Loot table test failed for '" + lootTable.getName() + "': " + exception);
            return;
        }

        player.getInventory().clear();
        var overflow = player.getInventory().addItem(generatedLoot.toArray(ItemStack[]::new));
        overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        sender.sendMessage(Component.text("Replaced your inventory with loot from '" + lootTable.getName() + "'.",
                NamedTextColor.GREEN));
        if (!overflow.isEmpty()) {
            sender.sendMessage(Component.text("Items that did not fit were dropped at your location.",
                    NamedTextColor.YELLOW));
        }
    }

    @TabComplete(value = "loottable test", argument = 0)
    public List<String> completeLootTables(CommandSender sender, String[] args) {
        LootTableManager lootTableManager = moduleManager.getModule(LootTableManager.class);
        return lootTableManager == null ? List.of()
                : lootTableManager.getLootTables().stream().map(WrappedLootTable::getName).distinct().toList();
    }

    private LootTableManager getLootTableManager(CommandSender sender) {
        LootTableManager lootTableManager = moduleManager.getModule(LootTableManager.class);
        if (lootTableManager == null) {
            sender.sendMessage(Component.text("The loot-table manager is unavailable.", NamedTextColor.RED));
        }
        return lootTableManager;
    }

    private boolean isEnabled(YggdrasilModule module) {
        return moduleManager.isEnabled(module.getClass().asSubclass(YggdrasilModule.class));
    }

    private YggdrasilModule findModule(String key) {
        try {
            return moduleManager.getModule(key);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}



