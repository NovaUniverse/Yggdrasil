package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.novauniverse.yggdrasil.gameengine.YggdrasilGameEngine;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import net.novauniverse.yggdrasil.utils.JsonUtils;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Loads map definitions from JSON files and exposes the parsed maps to map pickers. */
public class MapRepository {
    private final List<GameMapData> maps = new ArrayList<>();

    /** Creates an empty repository for map definitions. */
    public MapRepository() {
    }

    /**
     * Reads non-recursive {@code *.json} map definitions from {@code dataDirectory}.
     * Each definition's relative {@code template} path is resolved against {@code mapsDirectory}.
     * The two directories may be the same.
     * <p>
     * Loading is atomic: if any definition is invalid or unreadable, the repository keeps its
     * previously loaded maps.
     *
     * @param dataDirectory directory containing map JSON files; created if missing
     * @param mapsDirectory root directory against which template paths are resolved
     * @throws IOException if a map definition cannot be read or validated
     */
    public void readMaps(File dataDirectory, File mapsDirectory) throws IOException {
        Path dataPath = Objects.requireNonNull(dataDirectory, "dataDirectory").toPath()
                .toAbsolutePath().normalize();
        Path templateRoot = Objects.requireNonNull(mapsDirectory, "mapsDirectory").toPath()
                .toAbsolutePath().normalize();
        YggdrasilLogger logger = gameEngineLogger();
        if (logger != null) {
            logger.debug("Loading map definitions from " + dataPath + ".");
        }
        Files.createDirectories(dataPath);

        List<Path> definitionFiles;
        try (var files = Files.list(dataPath)) {
            definitionFiles = files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }

        List<GameMapData> parsedMaps = new ArrayList<>(definitionFiles.size());
        Set<String> names = new HashSet<>();
        for (Path definitionFile : definitionFiles) {
            GameMapData map = readMap(definitionFile, templateRoot);
            if (!names.add(map.name().toLowerCase(Locale.ROOT))) {
                throw new IOException("Duplicate map name '" + map.name() + "' in " + definitionFile + ".");
            }
            parsedMaps.add(map);
        }

        maps.clear();
        maps.addAll(parsedMaps);
        if (logger != null) {
            logger.debug("Loaded " + parsedMaps.size() + " map definition(s).");
        }
    }

    /** Removes all map definitions currently held by this repository. */
    public void clear() {
        this.maps.clear();
    }

    /**
     * Returns a mutable snapshot of the currently loaded map definitions.
     *
     * @return copy of the loaded maps
     */
    public List<GameMapData> getMaps() {
        return new ArrayList<>(this.maps);
    }

    private static GameMapData readMap(Path definitionFile, Path templateRoot) throws IOException {
        YggdrasilLogger logger = gameEngineLogger();
        if (logger != null) {
            logger.debug("Reading map definition " + definitionFile + ".");
        }
        JsonObject json;
        try (Reader reader = Files.newBufferedReader(definitionFile)) {
            JsonElement root = JsonParser.parseReader(reader);
            try {
                json = JsonUtils.requiredObject(root, "map definition root");
            } catch (IllegalArgumentException exception) {
                throw new IOException("Map definition must contain a JSON object: " + definitionFile, exception);
            }
        } catch (com.google.gson.JsonParseException exception) {
            throw new IOException("Invalid JSON in map definition " + definitionFile + ".", exception);
        }
        if (logger != null) {
            logger.trace("Map definition JSON from " + definitionFile + ": " + json);
        }

        String name;
        String displayName;
        String description;
        String template;
        try {
            name = JsonUtils.requiredString(json, "name").trim();
            displayName = JsonUtils.requiredString(json, "display_name").trim();
            description = Objects.requireNonNullElse(JsonUtils.optionalString(json, "description"), "");
            template = JsonUtils.requiredString(json, "template").trim();
            if (name.isEmpty() || displayName.isEmpty() || template.isEmpty()) {
                throw new IllegalArgumentException("Required string properties cannot be blank.");
            }
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid map definition " + definitionFile + ": " + exception.getMessage(),
                    exception);
        }
        Map<String, JsonObject> modules = parseModules(json, definitionFile);
        Path templatePath;
        try {
            Path relativeTemplate = Path.of(template);
            if (relativeTemplate.isAbsolute()) {
                throw new IOException("Map template must be relative to the template directory in "
                        + definitionFile + ".");
            }
            templatePath = templateRoot.resolve(relativeTemplate).normalize();
        } catch (InvalidPathException exception) {
            throw new IOException("Invalid template path in map definition " + definitionFile + ".", exception);
        }
        if (!templatePath.startsWith(templateRoot) || templatePath.equals(templateRoot)) {
            throw new IOException("Map template path escapes the template directory in " + definitionFile + ".");
        }

        GameMapData map = new GameMapData(name, displayName, description, templatePath.toFile(), modules);
        if (logger != null) {
            logger.trace("Parsed map '" + name + "' (display name '" + displayName + "', "
                    + modules.size() + " module(s), template " + templatePath + ").");
        }
        return map;
    }

    private static Map<String, JsonObject> parseModules(JsonObject json, Path definitionFile) throws IOException {
        JsonObject modulesObject;
        try {
            modulesObject = JsonUtils.optionalObject(json, "modules");
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid map definition " + definitionFile + ": " + exception.getMessage(),
                    exception);
        }
        if (modulesObject == null) {
            return Map.of();
        }

        Map<String, JsonObject> modules = new LinkedHashMap<>();
        Set<String> normalizedNames = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : modulesObject.entrySet()) {
            String name = entry.getKey().trim();
            if (name.isEmpty()) {
                throw new IOException("Map definition contains a blank module key: " + definitionFile);
            }
            JsonObject moduleConfiguration;
            try {
                moduleConfiguration = JsonUtils.requiredObject(entry.getValue(), "module '" + name + "'");
            } catch (IllegalArgumentException exception) {
                throw new IOException("Invalid map definition " + definitionFile + ": " + exception.getMessage(),
                        exception);
            }
            if (!normalizedNames.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException("Duplicate map module key '" + name + "' in " + definitionFile + ".");
            }
            modules.put(name, moduleConfiguration);
        }
        return modules;
    }

    private static YggdrasilLogger gameEngineLogger() {
        YggdrasilGameEngine gameEngine = YggdrasilGameEngine.getInstance();
        return gameEngine == null ? null : gameEngine.getYggdrasilLogger();
    }
}
