package com.kltyton.luoyu.api;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;

/**
 * An animated, rain-intercepting radial surface. Coordinates are in blocks, yaw in radians.
 * Submit once per tick with the same key. The mesh and its two textures live in the resource pack.
 */
public record WaterCanopy(long key, String model, Vec3 crown, float yaw, boolean open,
                          int panels, float radius, float drop, float curvature, float permeability,
                          float scallop, int radialSegments) {
    /** Flat-panel surface with three radial intervals. */
    public WaterCanopy(long key, String model, Vec3 crown, float yaw, boolean open, int panels,
                       float radius, float drop, float curvature, float permeability) {
        this(key, model, crown, yaw, open, panels, radius, drop, curvature, permeability, 0, 0);
    }

    public WaterCanopy {
        Objects.requireNonNull(model);
        if (!Double.isFinite(crown.lengthSqr()) || !Float.isFinite(yaw) || panels < 3 || panels > 64
                || !(scallop >= 0 && scallop < 0.5f) || radialSegments < 0 || radialSegments > 128
                || !(radius > 0 && radius <= 4) || !(drop > 0 && drop <= 4)
                || !(curvature >= 0 && curvature <= 1) || !(permeability >= 0 && permeability <= 1)) {
            throw new IllegalArgumentException("Invalid canopy dimensions or pose");
        }
    }
}
