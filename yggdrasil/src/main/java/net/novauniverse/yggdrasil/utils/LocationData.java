package net.novauniverse.yggdrasil.utils;

import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Objects;

/**
 * Class storing data about a {@link org.bukkit.Location} minus the world itself. Useful for configuring locations in a world-agnostic way, and then applying them to a specific world later.
 */
public class LocationData {
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    /**
     * Creates location data from coordinates and rotation.
     *
     * @param x x coordinate
     * @param y y coordinate
     * @param z z coordinate
     * @param yaw yaw rotation
     * @param pitch pitch rotation
     */
    public LocationData(double x, double y, double z, float yaw, float pitch) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /**
     * Returns the x coordinate.
     *
     * @return x coordinate
     */
    public double getX() {
        return x;
    }

    /**
     * Returns the y coordinate.
     *
     * @return y coordinate
     */
    public double getY() {
        return y;
    }

    /**
     * Returns the z coordinate.
     *
     * @return z coordinate
     */
    public double getZ() {
        return z;
    }

    /**
     * Returns the x coordinate truncated toward zero.
     *
     * @return x coordinate without its fractional part
     */
    public int getBlockX() {
        return (int) x;
    }

    /**
     * Returns the y coordinate truncated toward zero.
     *
     * @return y coordinate without its fractional part
     */
    public int getBlockY() {
        return (int) y;
    }

    /**
     * Returns the z coordinate truncated toward zero.
     *
     * @return z coordinate without its fractional part
     */
    public int getBlockZ() {
        return (int) z;
    }

    /**
     * Returns the yaw rotation.
     *
     * @return yaw rotation
     */
    public float getYaw() {
        return yaw;
    }

    /**
     * Returns the pitch rotation.
     *
     * @return pitch rotation
     */
    public float getPitch() {
        return pitch;
    }

    /**
     * Sets the x coordinate and returns this instance.
     *
     * @param x new x coordinate
     * @return this location data
     */
    public LocationData setX(double x) {
        this.x = x;
        return this;
    }

    /**
     * Sets the y coordinate and returns this instance.
     *
     * @param y new y coordinate
     * @return this location data
     */
    public LocationData setY(double y) {
        this.y = y;
        return this;
    }

    /**
     * Sets the z coordinate and returns this instance.
     *
     * @param z new z coordinate
     * @return this location data
     */
    public LocationData setZ(double z) {
        this.z = z;
        return this;
    }

    /**
     * Sets the yaw rotation and returns this instance.
     *
     * @param yaw new yaw rotation
     * @return this location data
     */
    public LocationData setYaw(float yaw) {
        this.yaw = yaw;
        return this;
    }

    /**
     * Sets the pitch rotation and returns this instance.
     *
     * @param pitch new pitch rotation
     * @return this location data
     */
    public LocationData setPitch(float pitch) {
        this.pitch = pitch;
        return this;
    }

    /**
     * Creates a Bukkit location using this data and the supplied world.
     *
     * @param world world in which to create the location
     * @return Bukkit location with these coordinates and rotation
     */
    public Location apply(World world) {
        return new Location(world, x, y, z, yaw, pitch);
    }

    /**
     * Creates a new instance with centered x and z values, suitable for spawning players on a block.
     *
     * @return new location data centered on the current block's x/z coordinates
     */
    public LocationData centered() {
        return new LocationData(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, yaw, pitch);
    }

    /**
     * Returns a new block-position location with floored x, y, and z coordinates.
     *
     * @return location data with block-aligned coordinates
     */
    public LocationData toBlockPosition() {
        return new LocationData(Math.floor(x), Math.floor(y), Math.floor(z), yaw, pitch);
    }

    /**
     * Creates location data from the coordinates and rotation of a Bukkit location.
     *
     * @param location Bukkit location to copy
     * @return world-independent location data
     */
    public static LocationData fromLocation(Location location) {
        return new LocationData(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /**
     * Returns an independent copy of this location data.
     *
     * @return copied location data
     */
    @Override
    public LocationData clone() {
        return new LocationData(x, y, z, yaw, pitch);
    }

    /**
     * Creates location data from a Gson object. The x, y, and z fields are required; yaw and pitch default to zero.
     *
     * @param jsonObject JSON object containing the coordinates and optional rotation
     * @return the parsed location data
     */
    public static LocationData fromJsonObject(JsonObject jsonObject) {
        double x = JsonUtils.requiredDouble(jsonObject, "x");
        double y = JsonUtils.requiredDouble(jsonObject, "y");
        double z = JsonUtils.requiredDouble(jsonObject, "z");
        float yaw = Objects.requireNonNullElse(JsonUtils.optionalFloat(jsonObject, "yaw"), 0.0F);
        float pitch = Objects.requireNonNullElse(JsonUtils.optionalFloat(jsonObject, "pitch"), 0.0F);
        return new LocationData(x, y, z, yaw, pitch);
    }

    /**
     * Serializes this location, including yaw and pitch.
     *
     * @return JSON object containing coordinates and rotation
     */
    public JsonObject toJsonObject() {
        return toJsonObject(true);
    }

    /**
     * Serializes this location, optionally including yaw and pitch.
     *
     * @param includeRotation whether the JSON should contain {@code yaw} and {@code pitch}
     * @return a JSON object with the x, y, and z coordinates and optional rotation
     */
    public JsonObject toJsonObject(boolean includeRotation) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("x", x);
        jsonObject.addProperty("y", y);
        jsonObject.addProperty("z", z);
        if(includeRotation) {
            jsonObject.addProperty("yaw", yaw);
            jsonObject.addProperty("pitch", pitch);
        }
        return jsonObject;
    }

    public IntVector3 toIntVector3() {
        return new IntVector3(this.getBlockX(), this.getBlockY(), this.getBlockZ());
    }
}
