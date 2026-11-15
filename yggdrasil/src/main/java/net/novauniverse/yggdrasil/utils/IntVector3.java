package net.novauniverse.yggdrasil.utils;

import org.bukkit.Location;
import org.bukkit.util.Vector;

public class IntVector3 {
    private int x;
    private int y;
    private int z;

    public IntVector3() {
        this(0, 0, 0);
    }

    public IntVector3(Location location) {
        this(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public IntVector3(LocationData locationData) {
        this(locationData.getBlockX(), locationData.getBlockY(), locationData.getBlockZ());
    }

    public IntVector3(IntVector3 other) {
        this(other.x, other.y, other.z);
    }

    public IntVector3(Vector vector) {
        this(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
    }

    public IntVector3(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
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

    @Override
    public boolean equals(Object obj) {
        if(obj instanceof IntVector3 other) {
            return this.x == other.x && this.y == other.y && this.z == other.z;
        }

        if(obj instanceof Location other) {
            return this.x == other.getBlockX() && this.y == other.getBlockY() && this.z == other.getBlockZ();
        }

        if(obj instanceof LocationData other) {
            return this.x == other.getX() && this.y == other.getY() && this.z == other.getZ();
        }

        return super.equals(obj);
    }
}
