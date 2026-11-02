package net.novauniverse.yggdrasil.gameengine.modules.gamelobby;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.map.GameLobbyMap;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.map.GameLobbyMapPicker;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.events.GameLobbyCountdownFinishedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.events.GameLobbyCountdownStartedEvent;
import net.novauniverse.yggdrasil.gameengine.modules.gamelobby.events.GameLobbyCountdownStoppedEvent;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
import net.novauniverse.yggdrasil.module.modules.multiverse.ManagedWorld;
import net.novauniverse.yggdrasil.module.modules.multiverse.MultiverseManager;
import net.novauniverse.yggdrasil.task.Task;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.task.Timer;
import net.novauniverse.yggdrasil.utils.LocationData;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Manages the pre-game lobby world, map selection, player setup, and start countdown. */
public class GameLobby extends YggdrasilModule implements Listener, GameLobbyMapPicker {
    private static final Sound COUNTDOWN_PLING = Sound.sound(
            Key.key("block.note_block.pling"), Sound.Source.BLOCK, 1.0F, 1.0F);
    private final List<GameLobbyMap> maps = new ArrayList<>();
    private GameLobbyMapPicker mapPicker;
    private GameLobbyMap activeMap = null;
    private ManagedWorld world = null;
    private GameManager gameManager = null;
    private final BossBar countdownBar;
    private Task bossbarTask;
    private Task lobbyTasks;
    private Timer countdown;

    /** Creates the lobby module with itself as the default map picker. */
    public GameLobby() {
        super("game_lobby");
        this.mapPicker = this;
        this.countdownBar = BossBar.bossBar(Component.empty(), 0F, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        addDependency(MultiverseManager.class);
        addDependency(GameManager.class);
    }

    private void clearBossBar() {
        Bukkit.getOnlinePlayers().forEach(this.countdownBar::removeViewer);
    }

    @Override
    public void onLoad() {
        this.countdown = new Timer(getPlugin(), 60 * 1000, TimeMode.Milliseconds);
        this.countdown.setCallback(() -> {
            this.clearBossBar();
            Bukkit.getPluginManager().callEvent(new GameLobbyCountdownFinishedEvent());
            this.gameManager.startGame();
        });

        this.bossbarTask = new Task(getPlugin(), () -> {
            if (this.countdown.isRunning()) {
                long initial = this.countdown.getTime();
                long left = this.countdown.getTimeLeft();
                float progress = (float) left / initial;
                double secondsLeft = left / 1000.0;
                this.countdownBar.progress(progress);
                this.countdownBar.name(Component.text("Game starting in ", NamedTextColor.GOLD)
                        .append(Component.text(String.format("%.1f", secondsLeft), NamedTextColor.YELLOW)
                                .decorate(TextDecoration.BOLD))
                        .append(Component.text(" seconds", NamedTextColor.GOLD)));
            }
        }, 2L, TimeMode.Ticks);

        this.lobbyTasks = new Task(getPlugin(), () -> {
            if (this.world != null && this.activeMap != null) {
                this.world.getWorld().ifPresent(world -> {
                    if(this.activeMap.tpBackY() != null) {
                        world.getPlayers().stream().filter(p -> p.getLocation().getBlockY() < this.activeMap.tpBackY()).forEach(p -> {
                            p.teleport(this.activeMap.spawnLocation().apply(world));
                            p.setFallDistance(0);
                        });
                    }
                });
            }
        }, 10L, TimeMode.Ticks);
        lobbyTasks.start();

        this.countdown.addHook(30 * 1000L, () -> {
            playCountdownSound();
            Bukkit.getServer().broadcast(Component.text("Game starting in ", NamedTextColor.GOLD)
                    .append(Component.text("30 seconds!", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD)));
        });

        this.countdown.addRepeatingHook(1000L, () -> {
            long secondsLeft = this.countdown.getTimeLeft() / 1000L;
            if (secondsLeft <= 10 && secondsLeft > 0) {
                playCountdownSound();
                Title title = Title.title(
                        Component.text(secondsLeft, countdownTitleColor(secondsLeft)).decorate(TextDecoration.BOLD),
                        Component.text("Game starting", NamedTextColor.GOLD),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(1250L), Duration.ZERO));
                Bukkit.getOnlinePlayers().forEach(player -> player.showTitle(title));
            }
        });
    }

    private static void playCountdownSound() {
        Bukkit.getOnlinePlayers().forEach(player -> player.playSound(COUNTDOWN_PLING));
    }

    private static TextColor countdownTitleColor(long secondsLeft) {
        float progress = Math.clamp(secondsLeft / 10.0F, 0.0F, 1.0F);
        int red = Math.round(255.0F * (1.0F - progress));
        int green = Math.round(255.0F * progress);
        return TextColor.color(red, green, 0);
    }

    /**
     * Returns whether lobby join and damage handlers should currently apply.
     *
     * @return {@code true} while a lobby map is active and the game has not started
     */
    public boolean isEnableEvents() {
        if(gameManager.getGame() != null) {
            if(gameManager.getGame().hasStarted()) {
                return false;
            }
        }
        return this.activeMap != null && this.world != null;
    }

    /**
     * Prepares a joining player for the active lobby map.
     *
     * @param event player-join event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if(!isEnableEvents()) {
            return;
        }
        Player player = event.getPlayer();
        player.setGameMode(GameMode.ADVENTURE);
        player.getInventory().clear();
        player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue());
        player.setFoodLevel(20);
        player.clearActivePotionEffects();
        player.teleport(this.activeMap.spawnLocation().centered().apply(this.world.getWorld().orElseThrow()));

        if (this.countdown != null && this.countdown.isRunning()) {
            countdownBar.addViewer(player);
        }
    }

    /**
     * Cancels damage to players while the lobby is active.
     *
     * @param event entity-damage event
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if(!isEnableEvents()) {
            return;
        }

        if(event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    /**
     * Removes a departing player from the countdown boss bar.
     *
     * @param event player-quit event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.countdownBar.removeViewer(event.getPlayer());
    }

    /**
     * Prevents rain from starting in the managed lobby world.
     *
     * @param event weather-change event
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onWeatherChange(WeatherChangeEvent event) {
        if(this.world != null) {
            this.world.getWorld().ifPresent(world -> {
                if(world.getUID() == event.getWorld().getUID() && event.toWeatherState()) {
                    event.setCancelled(true);
                }
            });
        }
    }

    @Override
    /** Loads the selected lobby template and starts lobby maintenance tasks. */
    public void onEnable() {
        this.gameManager = Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class);
        if (this.gameManager == null) {
            this.fail("GameManager is not available.");
        }

        GameLobbyMap map = this.mapPicker.pickMap();
        if (map == null) {
            this.fail("MapPicker did not return a map. Please ensure that there are maps available in the GameLobbyMapPicker and that loadLobbyMaps has been called before enabling the GameLobby module.");
        }
        this.activeMap = map;

        if(!map.templateFile().exists()) {
            this.fail("Lobby map template file does not exist: " + map.templateFile());
        }

        MultiverseManager multiverseManager = Yggdrasil.getInstance().getModuleManager().getModule(MultiverseManager.class);
        if (multiverseManager == null) {
            this.fail("MultiverseManager is not available.");
        }
        this.world = multiverseManager.create("game_lobby")
                .fromTemplate(map.templateFile().toPath())
                .ownedBy(this.getPlugin())
                .withAutosave(false)
                .withRetention(MultiverseManager.Retention.TEMPORARY)
                .withPlayerUnloadAction(MultiverseManager.PlayerUnloadAction.KICK)
                .build();

        World bukkitWorld = this.world.getWorld().orElseThrow();
        bukkitWorld.setDifficulty(Difficulty.PEACEFUL);
        bukkitWorld.setSpawnLocation(map.spawnLocation().apply(bukkitWorld));
        bukkitWorld.setThundering(false);
        bukkitWorld.setClearWeatherDuration(Integer.MAX_VALUE);
        bukkitWorld.setGameRule(GameRules.SPAWN_MOBS, false);
        bukkitWorld.setGameRule(GameRules.FALL_DAMAGE, false);
        if (map.worldBorder() != null) {
            bukkitWorld.getWorldBorder().setCenter(map.worldBorder().x(), map.worldBorder().z());
            bukkitWorld.getWorldBorder().setSize(map.worldBorder().size());
        }

        if(map.lockTime() != null) {
            bukkitWorld.setTime(map.lockTime());
            bukkitWorld.setGameRule(GameRules.ADVANCE_TIME, false);
        }

        this.bossbarTask.start();
    }

    @Override
    /** Stops lobby tasks and countdowns, restores viewers, and unloads the lobby world. */
    public void onDisable() {
        if (this.world != null) {
            this.world.unload();
            this.world = null;
        }

        Task.tryStop(bossbarTask);
        Task.tryStop(lobbyTasks);

        if (this.countdown != null) {
            this.stopCountdown();
            this.countdown = null;
        }
        this.clearBossBar();
        this.activeMap = null;
    }

    /**
     * Returns a mutable snapshot of the configured lobby maps.
     *
     * @return copy of the lobby-map list
     */
    public List<GameLobbyMap> getMaps() {
        return new ArrayList<>(this.maps);
    }

    /**
     * Returns the selected map while the lobby is enabled.
     *
     * @return active map, or {@code null} if none is selected
     */
    public @Nullable GameLobbyMap getActiveMap() {
        return this.activeMap;
    }

    /** Removes all configured lobby maps. */
    public void clearMaps() {
        this.maps.clear();
    }

    @Override
    /**
     * Selects a random configured map, or {@code null} if no maps are available.
     *
     * @return selected map, or {@code null}
     */
    public @Nullable GameLobbyMap pickMap() {
        if(maps.isEmpty()) {
            return null;
        }
        return maps.get((int) (Math.random() * maps.size()));
    }

    /** Starts the lobby's game-start countdown if it is not already running. */
    public void startCountdown() {
        if (this.countdown != null && !this.countdown.isRunning()) {
            if (!this.countdown.start()) {
                return;
            }
            Bukkit.getServer().getOnlinePlayers().forEach(countdownBar::addViewer);
            int timeSeconds = (int) (this.countdown.getTime() / 1000L);
            playCountdownSound();
            Bukkit.getServer().broadcast(Component.text("Game starting in ", NamedTextColor.GOLD)
                    .append(Component.text(timeSeconds + " seconds!", NamedTextColor.YELLOW)
                            .decorate(TextDecoration.BOLD)));
            Bukkit.getPluginManager().callEvent(new GameLobbyCountdownStartedEvent(this.countdown.getTime()));
        }
    }

    /** Stops the lobby countdown and removes its boss bar from all viewers. */
    public void stopCountdown() {
        if (this.countdown != null && this.countdown.stop()) {
            Bukkit.getPluginManager().callEvent(new GameLobbyCountdownStoppedEvent());
        }

        this.clearBossBar();
    }

    /**
     * Returns whether the lobby game-start countdown is active.
     *
     * @return {@code true} if the countdown is running
     */
    public boolean isCountdownRunning() {
        return this.countdown != null && this.countdown.isRunning();
    }

    /**
     * Reads non-recursive JSON lobby-map definitions, replacing current maps only after successful parsing.
     *
     * @param dataDirectory directory containing JSON map definitions; created if missing
     * @param templateDirectory root directory against which template paths are resolved
     * @throws IOException if a definition cannot be read or validated
     */
    public void loadLobbyMaps(File dataDirectory, File templateDirectory) throws IOException {
        Path dataPath = Objects.requireNonNull(dataDirectory, "dataDirectory").toPath()
                .toAbsolutePath().normalize();
        Path templateRoot = Objects.requireNonNull(templateDirectory, "templateDirectory").toPath()
                .toAbsolutePath().normalize();
        Files.createDirectories(dataPath);

        List<Path> definitionFiles;
        try (var files = Files.list(dataPath)) {
            definitionFiles = files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }

        List<GameLobbyMap> parsedMaps = new ArrayList<>(definitionFiles.size());
        Set<String> names = new HashSet<>();
        for (Path definitionFile : definitionFiles) {
            GameLobbyMap map = readLobbyMap(definitionFile, templateRoot);
            if (!names.add(map.name().toLowerCase(Locale.ROOT))) {
                throw new IOException("Duplicate lobby map name '" + map.name() + "' in " + definitionFile + ".");
            }
            parsedMaps.add(map);
        }

        this.maps.clear();
        this.maps.addAll(parsedMaps);
    }

    /**
     * Sets the strategy used to select the lobby map.
     *
     * @param mapPicker map selection strategy
     */
    public void setMapPicker(GameLobbyMapPicker mapPicker) {
        this.mapPicker = mapPicker;
    }

    /**
     * Returns the current lobby-map selection strategy.
     *
     * @return current picker
     */
    public GameLobbyMapPicker getMapPicker() {
        return mapPicker;
    }

    private static GameLobbyMap readLobbyMap(Path definitionFile, Path templateRoot) throws IOException {
        JsonObject json;
        try (Reader reader = Files.newBufferedReader(definitionFile)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root == null || !root.isJsonObject()) {
                throw new IOException("Lobby map definition must contain a JSON object: " + definitionFile);
            }
            json = root.getAsJsonObject();
        } catch (com.google.gson.JsonParseException exception) {
            throw new IOException("Invalid JSON in lobby map definition " + definitionFile + ".", exception);
        }

        String name = requiredString(json, "name", definitionFile);
        JsonObject spawnJson = requiredObject(json, "spawn_location", definitionFile);
        LocationData spawnLocation = parseLocation(spawnJson, definitionFile);
        File templateFile = parseTemplate(json, templateRoot, definitionFile);
        GameLobbyMap.WorldBorderData worldBorder = parseWorldBorder(json, definitionFile);
        Double tpBackY = optionalNumber(json, "tp_back_y", definitionFile);
        Integer lockTime = optionalInteger(json, "lock_time", definitionFile);
        Integer countdown = optionalInteger(json, "countdown", definitionFile);
        return new GameLobbyMap(name, templateFile, spawnLocation, worldBorder, tpBackY, lockTime, countdown, json);
    }

    private static String requiredString(JsonObject json, String key, Path definitionFile) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("Lobby map definition " + definitionFile + " requires a string '" + key + "' property.");
        }
        String result = value.getAsString().trim();
        if (result.isEmpty()) {
            throw new IOException("Lobby map definition " + definitionFile + " has a blank '" + key + "' property.");
        }
        return result;
    }

    private static JsonObject requiredObject(JsonObject json, String key, Path definitionFile) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonObject()) {
            throw new IOException("Lobby map definition " + definitionFile + " requires an object '" + key + "' property.");
        }
        return value.getAsJsonObject();
    }

    private static LocationData parseLocation(JsonObject json, Path definitionFile) throws IOException {
        double x = requiredNumber(json, "x", "spawn_location", definitionFile);
        double y = requiredNumber(json, "y", "spawn_location", definitionFile);
        double z = requiredNumber(json, "z", "spawn_location", definitionFile);
        double yawValue = optionalNumber(json, "yaw", "spawn_location", definitionFile, 0);
        double pitchValue = optionalNumber(json, "pitch", "spawn_location", definitionFile, 0);
        float yaw = (float) yawValue;
        float pitch = (float) pitchValue;
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IOException("Lobby map definition " + definitionFile
                    + " has a non-finite spawn_location rotation.");
        }
        return new LocationData(x, y, z, yaw, pitch);
    }

    private static File parseTemplate(JsonObject json, Path templateRoot, Path definitionFile) throws IOException {
        JsonElement value = json.get("template");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("Lobby map definition " + definitionFile
                    + " requires a string 'template' property.");
        }
        String template = value.getAsString().trim();
        if (template.isEmpty()) {
            throw new IOException("Lobby map definition 'template' cannot be blank: " + definitionFile);
        }
        try {
            Path relativeTemplate = Path.of(template);
            if (relativeTemplate.isAbsolute()) {
                throw new IOException("Lobby map template must be relative to the template directory: " + definitionFile);
            }
            Path templatePath = templateRoot.resolve(relativeTemplate).normalize();
            if (!templatePath.startsWith(templateRoot) || templatePath.equals(templateRoot)) {
                throw new IOException("Lobby map template path escapes the template directory: " + definitionFile);
            }
            return templatePath.toFile();
        } catch (InvalidPathException exception) {
            throw new IOException("Invalid template path in lobby map definition " + definitionFile + ".", exception);
        }
    }

    private static GameLobbyMap.WorldBorderData parseWorldBorder(JsonObject json, Path definitionFile)
            throws IOException {
        JsonElement value = json.get("worldborder");
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (!value.isJsonObject()) {
            throw new IOException("Lobby map definition 'worldborder' must be an object: " + definitionFile);
        }
        JsonObject border = value.getAsJsonObject();
        try {
            return new GameLobbyMap.WorldBorderData(
                    requiredNumber(border, "x", "worldborder", definitionFile),
                    requiredNumber(border, "z", "worldborder", definitionFile),
                    requiredNumber(border, "size", "worldborder", definitionFile));
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid worldborder in lobby map definition " + definitionFile + ".", exception);
        }
    }

    private static Double optionalNumber(JsonObject json, String key, Path definitionFile) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || value.isJsonNull()) {
            return null;
        }
        return number(value, key, definitionFile);
    }

    private static Integer optionalInteger(JsonObject json, String key, Path definitionFile) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IOException("Lobby map definition " + definitionFile + " requires an integer '" + key + "'.");
        }
        try {
            return value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new IOException("Lobby map definition " + definitionFile + " has an invalid integer '" + key + "'.",
                    exception);
        }
    }

    private static double optionalNumber(JsonObject json, String key, String parent, Path definitionFile,
                                         double defaultValue) throws IOException {
        JsonElement value = json.get(key);
        return value == null ? defaultValue : number(value, parent + "." + key, definitionFile);
    }

    private static double requiredNumber(JsonObject json, String key, String parent, Path definitionFile)
            throws IOException {
        JsonElement value = json.get(key);
        if (value == null) {
            throw new IOException("Lobby map definition " + definitionFile + " requires '" + parent + "." + key + "'.");
        }
        return number(value, parent + "." + key, definitionFile);
    }

    private static double number(JsonElement value, String key, Path definitionFile) throws IOException {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IOException("Lobby map definition " + definitionFile + " requires a numeric '" + key + "'.");
        }
        double result = value.getAsDouble();
        if (!Double.isFinite(result)) {
            throw new IOException("Lobby map definition " + definitionFile + " has a non-finite '" + key + "'.");
        }
        return result;
    }
}
