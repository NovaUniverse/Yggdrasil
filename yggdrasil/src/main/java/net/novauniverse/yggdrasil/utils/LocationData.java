package net.novauniverse.yggdrasil.utils;

import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Class storing data about a {@link org.bukkit.Location} minus the world itself. Useful for configuring locations in a world-agnostic way, and then applying them to a specific world later.
 */
public class LocationData {
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    /** Creates location data from coordinates and rotation. */
    public LocationData(double x, double y, double z, float yaw, float pitch) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /** Returns the x coordinate. */
    public double getX() {
        return x;
    }

    /** Returns the y coordinate. */
    public double getY() {
        return y;
    }

    /** Returns the z coordinate. */
    public double getZ() {
        return z;
    }

    /** Returns the yaw rotation. */
    public float getYaw() {
        return yaw;
    }

    /** Returns the pitch rotation. */
    public float getPitch() {
        return pitch;
    }

    /** Sets the x coordinate and returns this instance. */
    public LocationData setX(double x) {
        this.x = x;
        return this;
    }

    /** Sets the y coordinate and returns this instance. */
    public LocationData setY(double y) {
        this.y = y;
        return this;
    }

    /** Sets the z coordinate and returns this instance. */
    public LocationData setZ(double z) {
        this.z = z;
        return this;
    }

    /** Sets the yaw rotation and returns this instance. */
    public LocationData setYaw(float yaw) {
        this.yaw = yaw;
        return this;
    }

    /** Sets the pitch rotation and returns this instance. */
    public LocationData setPitch(float pitch) {
        this.pitch = pitch;
        return this;
    }

    /** Creates a Bukkit location using this data and the supplied world. */
    public Location apply(World world) {
        return new Location(world, x, y, z, yaw, pitch);
    }

    /**
     * Creates a new instance of {@link LocationData} with the same x, y, z, yaw, and pitch values as this instance, but with the centered x and z values, good for spawning players on a block.
     */
    public LocationData centered() {
        return new LocationData(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, yaw, pitch);
    }

    /**
     * Get a new instance of the BlockPosition of this location data, which is the same as this instance but without decimal points in the x, y and z values
     */
    public LocationData toBlockPosition() {
        return new LocationData(Math.floor(x), Math.floor(y), Math.floor(z), yaw, pitch);
    }

    /** Creates location data from the coordinates and rotation of a Bukkit location. */
    public static LocationData fromLocation(Location location) {
        return new LocationData(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /** Returns an independent copy of this location data. */
    @Override
    public LocationData clone() {
        return new LocationData(x, y, z, yaw, pitch);
    }

    /**
     * Create a {@link LocationData} object from a GSON object. x, y and z is mandatory, yaw and pitch are optional. If they are not present, they will be set to 0.
     * @param jsonObject The GSON object to create the {@link LocationData} from
     * @return the parsed location data
     */
    public static LocationData fromJsonObject(JsonObject jsonObject) {
        double x = jsonObject.get("x").getAsDouble();
        double y = jsonObject.get("y").getAsDouble();
        double z = jsonObject.get("z").getAsDouble();
        float yaw = jsonObject.has("yaw") ? jsonObject.get("yaw").getAsFloat() : 0;
        float pitch = jsonObject.has("pitch") ? jsonObject.get("pitch").getAsFloat() : 0;
        return new LocationData(x, y, z, yaw, pitch);
    }

    public JsonObject toJsonObject() {
        return toJsonObject(true);
    }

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
}

