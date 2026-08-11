package org.cloudstudios.homes.models;

import java.util.UUID;

/**
 * A stored home: owner UUID + a unique name + the saved location.
 * One row per home; the primary key is {@code (uuid, name)}.
 */
public final class Home {

    private final UUID uuid;
    private final String name;
    private final String world;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    public Home(UUID uuid, String name, String world,
                double x, double y, double z, float yaw, float pitch) {
        this.uuid = uuid;
        this.name = name;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public UUID uuid() { return uuid; }
    public String name() { return name; }
    public String world() { return world; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
