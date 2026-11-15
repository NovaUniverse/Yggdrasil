package net.novauniverse.yggdrasil.utils;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.UUID;

/** An integer block position associated with a specific world. */
public class WorldIntVector3 {
    private World world;
    private int x;
    private int y;
    private int z;

    public WorldIntVector3(World world) {
        this(world, 0, 0, 0);
    }

    public WorldIntVector3(Location location) {
        this(Objects.requireNonNull(location, "location").getWorld(), location.getBlockX(),
                location.getBlockY(), location.getBlockZ());
    }

    public WorldIntVector3(World world, LocationData locationData) {
        this(world, Objects.requireNonNull(locationData, "locationData").getBlockX(),
                locationData.getBlockY(), locationData.getBlockZ());
    }

    public WorldIntVector3(World world, WorldIntVector3 other) {
        this(world, Objects.requireNonNull(other, "other").x, other.y, other.z);
    }

    public WorldIntVector3(World world, IntVector3 other) {
        this(world, Objects.requireNonNull(other, "other").getX(), other.getY(), other.getZ());
    }

    public WorldIntVector3(World world, Vector vector) {
        this(world, Objects.requireNonNull(vector, "vector").getBlockX(),
                vector.getBlockY(), vector.getBlockZ());
    }

    public WorldIntVector3(World world, int x, int y, int z) {
        this.world = Objects.requireNonNull(world, "world");
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public World getWorld() {
        return world;
    }

    public void setWorld(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public int getZ() {
        return z;
    }

    public void setZ(int z) {
        this.z = z;
    }

    /** Creates a Bukkit location at this block position. */
    public Location toLocation() {
        return new Location(world, x, y, z);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof WorldIntVector3 other)) {
            return false;
        }
        UUID worldId = world.getUID();
        return x == other.x && y == other.y && z == other.z && worldId.equals(other.world.getUID());
    }

    @Override
    public int hashCode() {
        return Objects.hash(world.getUID(), x, y, z);
    }
}


