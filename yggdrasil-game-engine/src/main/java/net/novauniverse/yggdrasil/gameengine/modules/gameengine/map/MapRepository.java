package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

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
    }

    /** Removes all map definitions currently held by this repository. */
    public void clear() {
        this.maps.clear();
    }

    /** Returns a mutable snapshot of the currently loaded map definitions. */
    public List<GameMapData> getMaps() {
        return new ArrayList<>(this.maps);
    }

    private static GameMapData readMap(Path definitionFile, Path templateRoot) throws IOException {
        JsonObject json;
        try (Reader reader = Files.newBufferedReader(definitionFile)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root == null || !root.isJsonObject()) {
                throw new IOException("Map definition must contain a JSON object: " + definitionFile);
            }
            json = root.getAsJsonObject();
        } catch (com.google.gson.JsonParseException exception) {
            throw new IOException("Invalid JSON in map definition " + definitionFile + ".", exception);
        }

        String name = requiredString(json, "name", definitionFile);
        String displayName = requiredString(json, "displayName", definitionFile);
        String description = requiredString(json, "description", definitionFile);
        String template = requiredString(json, "template", definitionFile);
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

        return new GameMapData(name, displayName, description, templatePath.toFile(), modules);
    }

    private static Map<String, JsonObject> parseModules(JsonObject json, Path definitionFile) throws IOException {
        JsonElement modulesElement = json.get("modules");
        if (modulesElement == null) {
            return Map.of();
        }
        if (!modulesElement.isJsonObject()) {
            throw new IOException("Map definition 'modules' property must be an object: " + definitionFile);
        }

        Map<String, JsonObject> modules = new LinkedHashMap<>();
        Set<String> normalizedNames = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : modulesElement.getAsJsonObject().entrySet()) {
            String name = entry.getKey().trim();
            if (name.isEmpty()) {
                throw new IOException("Map definition contains a blank module key: " + definitionFile);
            }
            if (!entry.getValue().isJsonObject()) {
                throw new IOException("Configuration for map module '" + name + "' must be an object in "
                        + definitionFile + ".");
            }
            if (!normalizedNames.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException("Duplicate map module key '" + name + "' in " + definitionFile + ".");
            }
            modules.put(name, entry.getValue().getAsJsonObject());
        }
        return modules;
    }

    private static String requiredString(JsonObject json, String key, Path definitionFile) throws IOException {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("Map definition " + definitionFile + " requires a string '" + key + "' property.");
        }
        String result = value.getAsString();
        if (result.isBlank() && !key.equals("description")) {
            throw new IOException("Map definition " + definitionFile + " has a blank '" + key + "' property.");
        }
        return key.equals("description") ? result : result.trim();
    }
}
