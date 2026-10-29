package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map;

import com.google.gson.JsonObject;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable metadata parsed from one map definition JSON file.
 */
public record GameMapData(String name, String displayName, String description, File worldTemplateFile,
                          Map<String, JsonObject> modules) {
    /** Creates map metadata without any configured map modules. */
    public GameMapData(String name, String displayName, String description, File worldTemplateFile) {
        this(name, displayName, description, worldTemplateFile, Map.of());
    }

    /**
     * Creates map metadata with the configured map modules.
     *
     * @param name logical map name
     * @param displayName user-facing map name
     * @param description map description
     * @param worldTemplateFile resolved world template file or directory
     * @param modules map-module keys and their JSON configuration objects
     */
    public GameMapData(String name, String displayName, String description, File worldTemplateFile,
                       Map<String, JsonObject> modules) {
        this.name = requireText(name, "name");
        this.displayName = requireText(displayName, "displayName");
        this.description = Objects.requireNonNull(description, "description");
        this.worldTemplateFile = Objects.requireNonNull(worldTemplateFile, "worldTemplateFile");
        Objects.requireNonNull(modules, "modules");
        Map<String, JsonObject> moduleCopies = new LinkedHashMap<>();
        modules.forEach((moduleName, configuration) -> {
            String key = requireText(moduleName, "module name");
            JsonObject configCopy = Objects.requireNonNull(configuration, "module configuration").deepCopy();
            if (moduleCopies.putIfAbsent(key, configCopy) != null) {
                throw new IllegalArgumentException("Duplicate map module key: " + key);
            }
        });
        this.modules = Collections.unmodifiableMap(moduleCopies);
    }

    /**
     * Returns the unique logical name used to load this map.
     */
    @Override
    public String name() {
        return name;
    }

    /**
     * Returns the user-facing name for this map.
     */
    @Override
    public String displayName() {
        return displayName;
    }

    /**
     * Returns the map description.
     */
    @Override
    public String description() {
        return description;
    }

    /**
     * Returns the template file or directory resolved against the configured template folder.
     */
    @Override
    public File worldTemplateFile() {
        return worldTemplateFile;
    }

    /**
     * Returns the configured modules, with each JSON value copied to protect this data object.
     */
    @Override
    public Map<String, JsonObject> modules() {
        Map<String, JsonObject> copies = new LinkedHashMap<>();
        modules.forEach((moduleName, configuration) -> copies.put(moduleName, configuration.deepCopy()));
        return Collections.unmodifiableMap(copies);
    }

    private static String requireText(String value, String property) {
        String result = Objects.requireNonNull(value, property).trim();
        if (result.isEmpty()) {
            throw new IllegalArgumentException(property + " cannot be blank.");
        }
        return result;
    }
}
