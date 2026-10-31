package net.novauniverse.yggdrasil.module.modules.multiverse;

import net.kyori.adventure.text.Component;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.NamespacedKey;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Provides an API for creating, loading, unloading, and querying Yggdrasil-managed worlds.
 * <p>
 * The optional {@code multiverse.yml} integration provisions configured worlds automatically, but
 * consumers can also use {@link #create(String)} to create worlds at runtime without YAML entries.
 * All world lifecycle methods must be called on the server thread.
 */
public final class MultiverseManager extends YggdrasilModule implements Listener {
    private static final String CONFIG_FILE = "multiverse.yml";
    private static final String TEMPORARY_MARKER = ".yggdrasil-managed-temporary";
    private static final int MAX_TEMPLATE_ENTRIES = 100_000;
    private static final long MAX_TEMPLATE_BYTES = 2L * 1024L * 1024L * 1024L;

    private final Map<String, ManagedWorld> worlds = new LinkedHashMap<>();
    private List<WorldDefinition> definitions = List.of();
    private PlayerUnloadAction defaultPlayerUnloadAction = PlayerUnloadAction.SEND_TO_PRIMARY_WORLD;
    private boolean enabled;

    /** Creates the multiverse manager module. */
    public MultiverseManager() {
        super("multiverse_manager");
    }

    /**
     * Returns an immutable snapshot of all worlds currently known to this manager.
     *
     * @return managed world handles in registration order
     */
    public List<ManagedWorld> getManagedWorlds() {
        ensureMainThread();
        ensureEnabled();
        return List.copyOf(worlds.values());
    }

    /**
     * Returns the fallback player policy applied when a world has no per-world override.
     *
     * @return default player-unload policy
     */
    public PlayerUnloadAction getDefaultPlayerUnloadAction() {
        ensureEnabled();
        return defaultPlayerUnloadAction;
    }

    /**
     * Finds a managed world by logical name.
     *
     * @param name logical world name
     * @return the handle, or empty if the world is not managed
     */
    public Optional<ManagedWorld> getManagedWorld(String name) {
        ensureMainThread();
        ensureEnabled();
        Objects.requireNonNull(name, "name");
        return Optional.ofNullable(worlds.get(normalizeName(name)));
    }

    /**
     * Loads a managed world if it is currently unloaded. Existing permanent storage is reused; an existing
     * temporary path is replaced only when this handle is first provisioned.
     *
     * @param name logical world name
     * @return the managed world handle
     * @throws IllegalArgumentException if no managed world has that name
     */
    public ManagedWorld loadWorld(String name) {
        ensureMainThread();
        ensureEnabled();
        ManagedWorld managedWorld = requireManagedWorld(name);
        load(managedWorld);
        return managedWorld;
    }

    /**
     * Starts a fluent configuration for a new managed world.
     *
     * @param name unique logical name for the world
     * @return a builder that must be given exactly one source before {@link WorldBuilder#build()}; permanent storage
     * is reused when present, while temporary storage is replaced when this handle is first provisioned
     */
    public WorldBuilder create(String name) {
        ensureMainThread();
        ensureEnabled();
        validateWorldName(name);
        return new WorldBuilder(this, name);
    }

    private ManagedWorld registerBuiltWorld(WorldDefinition definition) {
        ensureMainThread();
        ensureEnabled();
        if (!definition.owner().isEnabled()) {
            throw new IllegalStateException("Cannot create a world for a disabled owner plugin: "
                    + definition.owner().getName());
        }
        String normalizedName = normalizeName(definition.name());
        if (worlds.containsKey(normalizedName)) {
            throw new IllegalArgumentException("A managed world named '" + definition.name() + "' already exists.");
        }
        ManagedWorld managedWorld = new ManagedWorld(this, definition);
        worlds.put(normalizedName, managedWorld);
        try {
            load(managedWorld);
        } catch (RuntimeException | Error exception) {
            worlds.remove(normalizedName, managedWorld);
            if (managedWorld.world() != null) {
                try {
                    Bukkit.unloadWorld(managedWorld.world(), true);
                    managedWorld.setWorld(null);
                } catch (RuntimeException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            if (definition.retention() == Retention.TEMPORARY && managedWorld.worldPath() != null) {
                try {
                    deleteManagedWorldFolder(managedWorld.worldPath(), definition.owner(), false);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
        return managedWorld;
    }

    /**
     * Unloads a managed world, saving it first and applying the world's player policy.
     * The primary server world cannot be unloaded.
     *
     * @param name logical world name
     * @return {@code true} if unloaded; {@code false} if player handling or Paper prevented unloading
     */
    public boolean unloadWorld(String name) {
        return unloadWorld(name, true);
    }

    /**
     * Unloads a managed world, optionally saving it first and applying the world's player policy.
     * The primary server world cannot be unloaded.
     *
     * @param name logical world name
     * @param save whether Paper should save the world as part of unloading
     * @return {@code true} if unloaded; {@code false} if player handling or Paper prevented unloading
     */
    public boolean unloadWorld(String name, boolean save) {
        ensureMainThread();
        ensureEnabled();
        return unload(requireManagedWorld(name), save);
    }

    /** Loads the optional multiverse configuration and validates its world definitions. */
    @Override
    public void onLoad() {
        definitions = List.of();
        Path configPath = getPlugin().getDataFolder().toPath().resolve(CONFIG_FILE);
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(configPath.toFile());
        } catch (IOException | InvalidConfigurationException exception) {
            getPlugin().getLogger().warning("Could not load " + CONFIG_FILE
                    + "; configured worlds will not be bootstrapped: " + exception.getMessage());
            return;
        }

        try {
            defaultPlayerUnloadAction = parseEnum(PlayerUnloadAction.class,
                    config.getString("default-unload-player-action",
                            config.getString("unload-player-action", "SEND_TO_PRIMARY_WORLD")),
                    "default-unload-player-action");
        } catch (IllegalArgumentException exception) {
            getPlugin().getLogger().warning("Invalid default unload-player action in " + CONFIG_FILE
                    + "; using " + defaultPlayerUnloadAction + ". " + exception.getMessage());
        }

        Object bootstrapValue = config.get("enable-multiverse", Boolean.FALSE);
        if (!(bootstrapValue instanceof Boolean bootstrapEnabled)) {
            getPlugin().getLogger().warning("Invalid enable-multiverse value in " + CONFIG_FILE
                    + "; configured worlds will not be bootstrapped. MultiverseManager remains available through the Java API.");
            return;
        }
        if (!bootstrapEnabled) {
            return;
        }

        try {
            List<WorldDefinition> parsedDefinitions = new ArrayList<>();
            Map<String, String> configuredNames = new LinkedHashMap<>();
            for (Map<?, ?> worldConfig : config.getMapList("worlds")) {
                WorldDefinition definition = parseDefinition(worldConfig);
                String normalizedName = normalizeName(definition.name());
                String previousName = configuredNames.putIfAbsent(normalizedName, definition.name());
                if (previousName != null) {
                    throw new IllegalArgumentException("World names must be unique ignoring case: " + definition.name());
                }
                parsedDefinitions.add(definition);
            }
            definitions = List.copyOf(parsedDefinitions);
        } catch (RuntimeException exception) {
            getPlugin().getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not bootstrap configured worlds from " + CONFIG_FILE
                            + "; MultiverseManager remains available through the Java API.", exception);
        }
    }

    /** Loads configured managed worlds on the server thread when the module is enabled. */
    @Override
    public void onEnable() {
        ensureMainThread();
        for (WorldDefinition definition : definitions) {
            ManagedWorld managedWorld = worlds.computeIfAbsent(normalizeName(definition.name()),
                    ignored -> new ManagedWorld(this, definition));
            load(managedWorld);
        }
        enabled = true;
    }

    /** Unloads managed worlds on shutdown and removes only managed temporary world folders. */
    @Override
    public void onDisable() {
        ensureMainThread();
        enabled = false;
        for (ManagedWorld managedWorld : List.copyOf(worlds.values())) {
            try {
                boolean unloaded = managedWorld.world() == null || unload(managedWorld,
                        managedWorld.getRetention() == Retention.PERMANENT);
                if (!unloaded || managedWorld.getRetention() != Retention.TEMPORARY
                        || managedWorld.worldPath() == null) {
                    continue;
                }
                deleteManagedWorldFolder(managedWorld.worldPath(), managedWorld.definition().owner());
                managedWorld.setWorldPath(null);
                managedWorld.resetInitialization();
            } catch (IOException | RuntimeException exception) {
                getPlugin().getLogger().log(java.util.logging.Level.SEVERE,
                        "Could not fully stop managed world '" + managedWorld.getName() + "'.", exception);
            }
        }
    }

    /**
     * Unloads worlds owned by a plugin as that plugin is disabled.
     *
     * @param event plugin-disable event
     */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        ensureMainThread();
        for (ManagedWorld managedWorld : List.copyOf(worlds.values())) {
            if (managedWorld.definition().owner() != event.getPlugin() || managedWorld.world() == null) {
                continue;
            }
            if (!unload(managedWorld, true)) {
                getPlugin().getLogger().severe("Could not unload world '" + managedWorld.getName()
                        + "' owned by disabling plugin " + event.getPlugin().getName() + ".");
            }
        }
    }

    private void load(ManagedWorld managedWorld) {
        if (managedWorld.world() != null) {
            return;
        }

        WorldDefinition definition = managedWorld.definition();
        if (!definition.owner().isEnabled()) {
            throw new IllegalStateException("Cannot load world '" + definition.name()
                    + "' while its owner plugin is disabled: " + definition.owner().getName());
        }
        NamespacedKey worldKey = worldKey(definition);
        Path targetPath = worldPath(definition);
        ensureSafeStoragePath(targetPath, definition.owner());
        if (Files.isSymbolicLink(targetPath)) {
            throw new IllegalArgumentException("Managed world folders cannot be symbolic links: " + targetPath);
        }
        if (definition.retention() == Retention.TEMPORARY && !managedWorld.hasBeenInitialized()
                && Files.exists(targetPath, LinkOption.NOFOLLOW_LINKS)) {
            World previousWorld = Bukkit.getWorld(worldKey);
            if (previousWorld != null) {
                unloadExistingWorldForReplacement(previousWorld, definition);
            }
            try {
                deleteManagedWorldFolder(targetPath, definition.owner(), false);
            } catch (IOException exception) {
                throw new IllegalStateException("Could not replace the existing temporary world '"
                        + definition.name() + "'.", exception);
            }
        }
        World alreadyLoaded = Bukkit.getWorld(worldKey);
        if (alreadyLoaded != null) {
            Path loadedPath = alreadyLoaded.getWorldPath().toAbsolutePath().normalize();
            if (!loadedPath.equals(targetPath)) {
                throw new IllegalStateException("World key " + worldKey
                        + " is loaded from unexpected storage path: " + loadedPath);
            }
            managedWorld.setWorld(alreadyLoaded);
            managedWorld.setWorldPath(loadedPath);
            alreadyLoaded.setAutoSave(definition.autosave());
            managedWorld.markInitialized();
            getPlugin().getLogger().info("Adopted already-loaded managed world '" + definition.name() + "'.");
            return;
        }
        if (definition.source() == WorldSource.TEMPLATE && !Files.exists(targetPath, LinkOption.NOFOLLOW_LINKS)) {
            importTemplate(definition.template(), targetPath);
        }
        managedWorld.setWorldPath(targetPath);
        if (definition.retention() == Retention.TEMPORARY) {
            try {
                Files.createDirectories(targetPath);
                Path marker = targetPath.resolve(TEMPORARY_MARKER);
                if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
                    if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(marker)) {
                        throw new IOException("Temporary-world ownership marker is not a regular file: " + marker);
                    }
                } else {
                    Files.createFile(marker);
                }
            } catch (IOException exception) {
                throw new IllegalStateException("Could not mark temporary world '" + definition.name() + "' as managed.", exception);
            }
        }

        WorldCreator creator = WorldCreator.ofKey(worldKey)
                .environment(definition.environment())
                .type(definition.preset());
        switch (definition.source()) {
            case SEED -> creator.seed(definition.seed());
            case RANDOM -> creator.seed(ThreadLocalRandom.current().nextLong());
            case BLANK -> creator.generator(new EmptyChunkGenerator());
            case TEMPLATE -> {
                // The template has been staged at the target path before Paper loads it.
            }
        }
        if (definition.generatorSettings() != null) {
            creator.generatorSettings(definition.generatorSettings());
        }

        World loadedWorld = creator.createWorld();
        if (loadedWorld == null) {
            throw new IllegalStateException("Paper did not create or load world '" + definition.name() + "'.");
        }
        managedWorld.setWorld(loadedWorld);
        managedWorld.setWorldPath(loadedWorld.getWorldPath().toAbsolutePath().normalize());
        if (!managedWorld.worldPath().equals(targetPath)) {
            Bukkit.unloadWorld(loadedWorld, true);
            managedWorld.setWorld(null);
            throw new IllegalStateException("Paper resolved world '" + definition.name() + "' to unexpected storage path: "
                    + managedWorld.worldPath());
        }
        loadedWorld.setAutoSave(definition.autosave());
        managedWorld.markInitialized();
        getPlugin().getLogger().info("Loaded managed world '" + definition.name() + "'.");
    }

    private void unloadExistingWorldForReplacement(World world, WorldDefinition definition) {
        if (isPrimaryWorld(world)) {
            throw new IllegalStateException("Refusing to replace the primary world.");
        }
        PlayerUnloadAction action = definition.unloadPlayerAction() == null
                ? defaultPlayerUnloadAction : definition.unloadPlayerAction();
        World primaryWorld = getPrimaryWorld();
        for (Player player : List.copyOf(world.getPlayers())) {
            if (action == PlayerUnloadAction.KICK) {
                player.kick(Component.text("The temporary world is being reset."));
            } else if (primaryWorld == null || primaryWorld == world
                    || !player.teleport(primaryWorld.getSpawnLocation())) {
                throw new IllegalStateException("Could not move " + player.getName()
                        + " out of the existing world before replacing it.");
            }
        }
        if (!world.getPlayers().isEmpty()) {
            throw new IllegalStateException("Players remain in the existing world; refusing to replace it.");
        }
        if (!Bukkit.unloadWorld(world, false)) {
            throw new IllegalStateException("Paper refused to unload the existing world before replacement.");
        }
    }

    private boolean unload(ManagedWorld managedWorld, boolean save) {
        World world = managedWorld.world();
        if (world == null) {
            return true;
        }
        if (isPrimaryWorld(world)) {
            getPlugin().getLogger().warning("Refusing to unload the primary server world '" + world.getName() + "'.");
            return false;
        }

        World primaryWorld = getPrimaryWorld();
        for (Player player : List.copyOf(world.getPlayers())) {
            PlayerUnloadAction playerAction = managedWorld.unloadPlayerAction() == null
                    ? defaultPlayerUnloadAction : managedWorld.unloadPlayerAction();
            if (playerAction == PlayerUnloadAction.KICK) {
                player.kick(Component.text("The world you are in is being unloaded."));
            } else if (primaryWorld == null || primaryWorld == world
                    || !player.teleport(primaryWorld.getSpawnLocation())) {
                getPlugin().getLogger().warning("Could not move " + player.getName()
                        + " to the primary world; keeping '" + world.getName() + "' loaded.");
                return false;
            }
        }
        if (!world.getPlayers().isEmpty()) {
            getPlugin().getLogger().warning("Players remain in world '" + world.getName()
                    + "'; keeping it loaded.");
            return false;
        }

        managedWorld.setWorldPath(world.getWorldPath().toAbsolutePath().normalize());
        if (!Bukkit.unloadWorld(world, save)) {
            getPlugin().getLogger().warning("Paper refused to unload world '" + world.getName() + "'.");
            return false;
        }
        managedWorld.setWorld(null);
        getPlugin().getLogger().info("Unloaded managed world '" + managedWorld.getName() + "'.");
        return true;
    }

    private void importTemplate(Path configuredTemplate, Path destination) {
        Path source = pathFromConfig(getPlugin(), configuredTemplate);
        if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("World template does not exist: " + source);
        }
        try {
            Path canonicalSource = source.toAbsolutePath().normalize().toRealPath();
            if (!canonicalSource.equals(source.toAbsolutePath().normalize())) {
                throw new IllegalArgumentException("Template paths cannot contain symbolic links: " + source);
            }
            source = canonicalSource;
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not resolve template path: " + source, exception);
        }
        Path primaryRoot = primarySaveRoot();
        if (source.toAbsolutePath().normalize().equals(primaryRoot)
                || source.toAbsolutePath().normalize().startsWith(primaryRoot)) {
            throw new IllegalArgumentException("The primary world cannot be used as a template source.");
        }

        Path staging = null;
        try {
            Files.createDirectories(destination.getParent());
            staging = Files.createTempDirectory(destination.getParent(), ".yggdrasil-template-");
            if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
                copyTemplateDirectory(source, staging);
            } else if (source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
                extractTemplateZip(source, staging);
            } else {
                throw new IllegalArgumentException("Template must be a folder or a .zip file: " + source);
            }
            if (!Files.isDirectory(staging.resolve("region"), LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalArgumentException("A dimension template must contain a region/ directory: " + source);
            }
            Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not import world template from " + source + ".", exception);
        } finally {
            if (staging != null && Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    deleteTree(staging);
                } catch (IOException exception) {
                    getPlugin().getLogger().warning("Could not remove template staging folder '" + staging + "'.");
                }
            }
        }
    }

    private static void copyTemplateDirectory(Path source, Path staging) throws IOException {
        Path normalizedSource = source.toAbsolutePath().normalize();
        try (var paths = Files.walk(normalizedSource)) {
            for (Path path : paths.toList()) {
                if (Files.isSymbolicLink(path)) {
                    throw new IOException("Template folders must not contain symbolic links: " + path);
                }
                Path relative = normalizedSource.relativize(path);
                Path destination = staging.resolve(relative).normalize();
                if (!destination.startsWith(staging)) {
                    throw new IOException("Invalid path in template folder: " + path);
                }
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                    Files.createDirectories(destination);
                } else {
                    Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private static void extractTemplateZip(Path archive, Path staging) throws IOException {
        long extractedBytes = 0L;
        int entryCount = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (++entryCount > MAX_TEMPLATE_ENTRIES) {
                    throw new IOException("Template archive contains too many entries.");
                }
                String entryName = entry.getName().replace('\\', '/');
                if (entryName.startsWith("/") || entryName.matches("^[A-Za-z]:.*")) {
                    throw new IOException("Template archive contains an absolute path: " + entryName);
                }
                Path relative = Path.of(entryName).normalize();
                if (relative.isAbsolute() || relative.startsWith("..")) {
                    throw new IOException("Template archive contains an unsafe path: " + entryName);
                }
                Path output = staging.resolve(relative).normalize();
                if (!output.startsWith(staging)) {
                    throw new IOException("Template archive entry escapes its destination: " + entryName);
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(output);
                } else {
                    Files.createDirectories(output.getParent());
                    try (var out = Files.newOutputStream(output)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            extractedBytes += read;
                            if (extractedBytes > MAX_TEMPLATE_BYTES) {
                                throw new IOException("Template archive exceeds the extraction size limit.");
                            }
                            out.write(buffer, 0, read);
                        }
                    }
                }
                zip.closeEntry();
            }
        }
    }

    private void deleteManagedWorldFolder(Path folder, Plugin owner) throws IOException {
        deleteManagedWorldFolder(folder, owner, true);
    }

    private void deleteManagedWorldFolder(Path folder, Plugin owner, boolean requireTemporaryMarker) throws IOException {
        Path normalized = folder.toAbsolutePath().normalize();
        Path namespacePath = managedNamespacePath(owner);
        Path dimensionsPath = namespacePath.getParent();
        if (!normalized.getParent().equals(namespacePath)) {
            throw new IOException("Refusing to delete a folder outside the Yggdrasil dimension namespace: " + normalized);
        }
        if (dimensionsPath == null || Files.isSymbolicLink(dimensionsPath) || Files.isSymbolicLink(namespacePath)) {
            throw new IOException("Refusing to delete through a symbolic-link dimension namespace: " + normalized);
        }
        if (Files.isSymbolicLink(normalized)) {
            throw new IOException("Refusing to delete a symbolic-link world folder: " + normalized);
        }
        Path marker = normalized.resolve(TEMPORARY_MARKER);
        if (requireTemporaryMarker && (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                || Files.isSymbolicLink(marker))) {
            throw new IOException("Refusing to delete an unmarked temporary world folder: " + normalized);
        }
        if (Files.exists(normalized, LinkOption.NOFOLLOW_LINKS)) {
            deleteTree(normalized);
            getPlugin().getLogger().info("Removed temporary world folder '" + normalized.getFileName() + "'.");
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private NamespacedKey worldKey(WorldDefinition definition) {
        return new NamespacedKey(definition.owner(), normalizeName(definition.name()));
    }

    private Path worldPath(WorldDefinition definition) {
        NamespacedKey key = worldKey(definition);
        Path namespaceRoot = primarySaveRoot().resolve("dimensions").resolve(key.getNamespace()).normalize();
        Path target = namespaceRoot.resolve(key.getKey()).normalize();
        if (!target.startsWith(namespaceRoot) || target.equals(namespaceRoot)) {
            throw new IllegalArgumentException("World key resolves outside the managed dimension namespace: " + key);
        }
        return target;
    }

    private void ensureSafeStoragePath(Path target, Plugin owner) {
        Path namespace = managedNamespacePath(owner);
        Path dimensions = namespace.getParent();
        if (dimensions == null || Files.isSymbolicLink(dimensions) || Files.isSymbolicLink(namespace)
                || Files.isSymbolicLink(target)) {
            throw new IllegalArgumentException("Managed dimension storage cannot use symbolic links: " + target);
        }
        if (!target.toAbsolutePath().normalize().getParent().equals(namespace)) {
            throw new IllegalArgumentException("Managed world path is outside Yggdrasil's namespace: " + target);
        }
    }

    private ManagedWorld requireManagedWorld(String name) {
        Objects.requireNonNull(name, "name");
        ManagedWorld managedWorld = worlds.get(normalizeName(name));
        if (managedWorld == null) {
            throw new IllegalArgumentException("No world is configured with name '" + name + "'.");
        }
        return managedWorld;
    }

    private boolean isPrimaryWorld(World world) {
        World primaryWorld = getPrimaryWorld();
        return primaryWorld != null && primaryWorld.getKey().equals(world.getKey());
    }

    private static World getPrimaryWorld() {
        World overworld = Bukkit.getWorld(NamespacedKey.minecraft("overworld"));
        if (overworld != null) {
            return overworld;
        }
        List<World> loadedWorlds = Bukkit.getWorlds();
        return loadedWorlds.isEmpty() ? null : loadedWorlds.getFirst();
    }

    private void ensureMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("World lifecycle operations must run on the server's main thread.");
        }
    }

    void ensureEnabled() {
        if (!enabled) {
            throw new IllegalStateException("MultiverseManager is not enabled.");
        }
    }

    private WorldDefinition parseDefinition(Map<?, ?> config) {
        String name = requiredString(config, "name");
        validateWorldName(name);
        WorldSource source = parseEnum(WorldSource.class, requiredString(config, "source"), "source");
        Retention retention = parseEnum(Retention.class,
                stringValue(valueOrDefault(config, "retention", "PERMANENT"), "retention"), "retention");
        World.Environment environment = parseEnum(World.Environment.class,
                stringValue(valueOrDefault(config, "environment", "NORMAL"), "environment"), "environment");
        boolean autosave = booleanValue(valueOrDefault(config, "autosave", Boolean.TRUE));
        PlayerUnloadAction unloadPlayerAction = config.containsKey("unload-player-action")
                ? parseEnum(PlayerUnloadAction.class, stringValue(config.get("unload-player-action"), "unload-player-action"),
                        "unload-player-action")
                : null;
        WorldType preset = parsePreset(config.get("preset"));
        String generatorSettings = optionalString(config.get("generator-settings"));

        if (generatorSettings != null && preset != WorldType.FLAT) {
            throw new IllegalArgumentException("generator-settings is supported only with preset: minecraft:flat (world "
                    + name + ").");
        }
        Long seed = null;
        Path template = null;
        switch (source) {
            case SEED -> seed = parseSeed(config.get("seed"), name);
            case TEMPLATE -> template = Path.of(requiredString(config, "template"));
            case RANDOM, BLANK -> {
                if (config.containsKey("seed")) {
                    throw new IllegalArgumentException("World source " + source.name().toLowerCase(Locale.ROOT)
                            + " does not accept a seed field (world " + name + ").");
                }
            }
        }
        if ((source == WorldSource.TEMPLATE || source == WorldSource.BLANK)
                && (config.containsKey("preset") || generatorSettings != null)) {
            throw new IllegalArgumentException("Template and blank worlds cannot specify presets or generator settings (world "
                    + name + ").");
        }
        return new WorldDefinition(name, source, seed, template, retention, environment, preset, generatorSettings,
                autosave, unloadPlayerAction, getPlugin());
    }

    private static WorldType parsePreset(Object value) {
        if (value == null) {
            return WorldType.NORMAL;
        }
        String preset = stringValue(value, "preset").toLowerCase(Locale.ROOT);
        if (preset.startsWith("minecraft:")) {
            preset = preset.substring("minecraft:".length());
        } else if (preset.contains(":")) {
            throw new IllegalArgumentException("Only built-in minecraft world presets are supported by Paper's WorldCreator.");
        }
        return parseEnum(WorldType.class, preset, "preset");
    }

    private static Long parseSeed(Object value, String worldName) {
        if (value == null) {
            throw new IllegalArgumentException("World source seed requires a seed value (world " + worldName + ").");
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String seed = value.toString().trim();
        if (seed.isEmpty()) {
            throw new IllegalArgumentException("Seed cannot be blank (world " + worldName + ").");
        }
        try {
            return Long.parseLong(seed);
        } catch (NumberFormatException ignored) {
            return (long) seed.hashCode();
        }
    }

    private static String requiredString(Map<?, ?> config, String key) {
        Object value = config.get(key);
        String result = value == null ? "" : value.toString().trim();
        if (result.isEmpty()) {
            throw new IllegalArgumentException("World configuration requires a non-blank '" + key + "'.");
        }
        return result;
    }

    private static String optionalString(Object value) {
        if (value == null) {
            return null;
        }
        String result = value.toString();
        return result.isBlank() ? null : result;
    }

    private static String stringValue(Object value, String key) {
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("Configuration value '" + key + "' cannot be blank.");
        }
        return value.toString().trim();
    }

    private static boolean booleanValue(Object value) {
        if (value instanceof Boolean result) {
            return result;
        }
        throw new IllegalArgumentException("Configuration value 'autosave' must be true or false.");
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> enumType, String value, String key) {
        String normalized = value.trim().replace('-', '_').toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(enumType, normalized);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid " + key + " value '" + value + "'. Expected one of: "
                    + String.join(", ", java.util.Arrays.stream(enumType.getEnumConstants())
                    .map(Enum::name).toList()) + ".", exception);
        }
    }

    private static String normalizeName(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static void validateWorldName(String name) {
        Objects.requireNonNull(name, "name");
        if (!name.matches("[A-Za-z0-9._-]+") || name.equals(".") || name.equals("..")) {
            throw new IllegalArgumentException("Invalid managed world name: " + name);
        }
    }

    private static Object valueOrDefault(Map<?, ?> config, String key, Object defaultValue) {
        return config.containsKey(key) ? config.get(key) : defaultValue;
    }

    private static Path pathFromConfig(Plugin plugin, Path configuredPath) {
        return configuredPath.isAbsolute()
                ? configuredPath.normalize()
                : plugin.getDataFolder().toPath().resolve(configuredPath).normalize();
    }

    private Path managedNamespacePath(Plugin owner) {
        return primarySaveRoot().resolve("dimensions")
                .resolve(new NamespacedKey(owner, "managed").getNamespace()).normalize();
    }

    private static Path primarySaveRoot() {
        World primaryWorld = getPrimaryWorld();
        if (primaryWorld == null) {
            throw new IllegalStateException("Cannot manage dimensions before the primary world is available.");
        }
        Path primaryDimensionPath = primaryWorld.getWorldPath().toAbsolutePath().normalize();
        NamespacedKey primaryKey = primaryWorld.getKey();
        Path namespaceDirectory = primaryDimensionPath.getParent();
        Path dimensionsDirectory = namespaceDirectory == null ? null : namespaceDirectory.getParent();
        if (primaryDimensionPath.getFileName().toString().equals(primaryKey.getKey())
                && namespaceDirectory != null
                && namespaceDirectory.getFileName().toString().equals(primaryKey.getNamespace())
                && dimensionsDirectory != null
                && dimensionsDirectory.getFileName().toString().equals("dimensions")
                && dimensionsDirectory.getParent() != null) {
            return dimensionsDirectory.getParent();
        }
        throw new IllegalStateException("Paper returned an unrecognized primary world path: " + primaryDimensionPath);
    }

    /** Defines whether a managed save is kept across module/server shutdown. */
    public enum Retention {
        /** Load existing dimension data when present, create only when missing, and keep it after unloading. */
        PERMANENT,
        /** Treat the path as disposable: replace existing data on first provisioning and delete it at shutdown. */
        TEMPORARY
    }

    /** Action applied to players occupying a world when it is unloaded. */
    public enum PlayerUnloadAction {
        /** Disconnect players from the server. */
        KICK,
        /** Teleport players to the primary overworld's spawn location. */
        SEND_TO_PRIMARY_WORLD
    }

    /** Fluent factory for creating one managed world from exactly one source. */
    public static final class WorldBuilder {
        private final MultiverseManager manager;
        private final String name;
        private WorldSource source;
        private Long seed;
        private Path template;
        private Retention retention = Retention.PERMANENT;
        private World.Environment environment = World.Environment.NORMAL;
        private WorldType preset = WorldType.NORMAL;
        private String generatorSettings;
        private boolean autosave = true;
        private PlayerUnloadAction unloadPlayerAction;
        private Plugin owner;

        private WorldBuilder(MultiverseManager manager, String name) {
            this.manager = manager;
            this.name = name;
        }

        /**
         * Uses the supplied numeric seed for normal world generation.
         *
         * @param seed world-generation seed
         * @return this builder
         */
        public WorldBuilder fromSeed(long seed) {
            selectSource(WorldSource.SEED);
            this.seed = seed;
            return this;
        }

        /**
         * Uses a numeric seed string or converts a seed phrase using Bukkit's string-seed hash behavior.
         *
         * @param seed numeric seed string or seed phrase
         * @return this builder
         */
        public WorldBuilder fromSeed(String seed) {
            selectSource(WorldSource.SEED);
            this.seed = parseSeed(seed, name);
            return this;
        }

        /**
         * Selects a random seed for normal world generation.
         *
         * @return this builder
         */
        public WorldBuilder random() {
            selectSource(WorldSource.RANDOM);
            return this;
        }

        /**
         * Creates a void world with an empty chunk generator.
         *
         * @return this builder
         */
        public WorldBuilder blank() {
            selectSource(WorldSource.BLANK);
            return this;
        }

        /**
         * Copies a dimension template from a folder or ZIP; the source is never linked or modified.
         *
         * @param template source folder or ZIP path
         * @return this builder
         */
        public WorldBuilder fromTemplate(Path template) {
            selectSource(WorldSource.TEMPLATE);
            this.template = Objects.requireNonNull(template, "template");
            return this;
        }

        /**
         * Sets whether this world's data is kept or removed when the manager shuts down.
         *
         * @param retention storage policy when the manager shuts down
         * @return this builder
         */
        public WorldBuilder withRetention(Retention retention) {
            this.retention = Objects.requireNonNull(retention, "retention");
            return this;
        }

        /**
         * Controls periodic world autosaving; it does not suppress explicit save-on-unload.
         *
         * @param autosave whether periodic saving is enabled
         * @return this builder
         */
        public WorldBuilder withAutosave(boolean autosave) {
            this.autosave = autosave;
            return this;
        }

        /**
         * Sets the Bukkit environment used when creating the world.
         *
         * @param environment dimension environment
         * @return this builder
         */
        public WorldBuilder withEnvironment(World.Environment environment) {
            this.environment = Objects.requireNonNull(environment, "environment");
            return this;
        }

        /**
         * Accepts a Paper WorldType name, optionally prefixed with {@code minecraft:}.
         *
         * @param preset world type name
         * @return this builder
         */
        public WorldBuilder withPreset(String preset) {
            this.preset = parsePreset(Objects.requireNonNull(preset, "preset"));
            return this;
        }

        /**
         * Sets Paper generator-settings JSON; Paper currently uses these settings for flat worlds.
         *
         * @param generatorSettings generator-settings JSON
         * @return this builder
         */
        public WorldBuilder withGeneratorSettings(String generatorSettings) {
            this.generatorSettings = Objects.requireNonNull(generatorSettings, "generatorSettings");
            return this;
        }

        /**
         * Sets the player handling policy for this world; when omitted, the manager fallback applies.
         *
         * @param action policy for players present when the world unloads
         * @return this builder
         */
        public WorldBuilder withPlayerUnloadAction(PlayerUnloadAction action) {
            this.unloadPlayerAction = Objects.requireNonNull(action, "action");
            return this;
        }

        /**
         * Assigns this world to a plugin. Its namespace is used for dimension storage, and the world is unloaded
         * when that plugin disables. If omitted, Yggdrasil owns the world.
         *
         * @param owner enabled plugin that owns this world
         * @return this builder
         */
        public WorldBuilder ownedBy(Plugin owner) {
            Plugin value = Objects.requireNonNull(owner, "owner");
            if (!value.isEnabled()) {
                throw new IllegalArgumentException("World owner plugin must be enabled: " + value.getName());
            }
            this.owner = value;
            return this;
        }

        /**
         * Validates options, loads existing storage for permanent worlds or replaces temporary storage on first
         * provisioning, and returns the managed handle.
          *
          * @return managed world handle
          * @throws IllegalStateException if the configuration is invalid or no world source was selected
         */
        public ManagedWorld build() {
            if (source == null) {
                throw new IllegalStateException("A world source must be selected before build().");
            }
            if ((source == WorldSource.BLANK || source == WorldSource.TEMPLATE)
                    && (preset != WorldType.NORMAL || generatorSettings != null)) {
                throw new IllegalStateException("Blank and template worlds cannot use world presets or generator settings.");
            }
            if (generatorSettings != null && preset != WorldType.FLAT) {
                throw new IllegalStateException("Generator settings are supported only with the FLAT preset.");
            }
            return manager.registerBuiltWorld(new WorldDefinition(name, source, seed, template, retention,
                    environment, preset, generatorSettings, autosave, unloadPlayerAction,
                    owner == null ? manager.getPlugin() : owner));
        }

        private void selectSource(WorldSource source) {
            if (this.source != null) {
                throw new IllegalStateException("A world source has already been selected: " + this.source + ".");
            }
            this.source = source;
        }
    }

    enum WorldSource {
        SEED,
        RANDOM,
        BLANK,
        TEMPLATE
    }

    record WorldDefinition(String name, WorldSource source, Long seed, Path template, Retention retention,
                           World.Environment environment, WorldType preset, String generatorSettings,
                           boolean autosave, PlayerUnloadAction unloadPlayerAction, Plugin owner) {
    }

    private static final class EmptyChunkGenerator extends ChunkGenerator {
    }
}




