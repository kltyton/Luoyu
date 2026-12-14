package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.host.LumenMcCompat;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A bounded sample of rain in open air. GPU-only flight is clipped to the weather surface.
 * Only fully traced RainDropFlight contacts can leave a mark or feed a reservoir.
 */
final class RainAirColumns {
    private static final int LIMIT = 11;
    private static final int SIZE = 2 * LIMIT + 1;
    private final Vec3[] bases = new Vec3[SIZE * SIZE];
    private final int[] seeds = new int[SIZE * SIZE];
    private final BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
    private int count, layers;
    private float strength;

    void clear() { count = 0; }

    void update(ClientLevel level, Vec3 eye, int radius, float intensity, float rate) {
        count = 0;
        if (rate <= 0 || intensity <= 0) return;
        int r = Math.min(radius, LIMIT);
        // Sweep one continuous threshold through the column. Recomputing the layer
        // count and gating each layer independently used to switch whole sheets on.
        float density = Mth.clamp(rate / 19.0f, 3.0f, 12.0f) * Math.min(1.0f, intensity);
        layers = (int) Math.ceil(density);
        strength = density;
        int cx = Mth.floor(eye.x), cz = Mth.floor(eye.z);
        for (int z = cz-r; z <= cz+r; ++z) {
            for (int x = cx-r; x <= cx+r; ++x) {
                int dx = x-cx, dz = z-cz;
                if (dx*dx + dz*dz > r*r) continue;
                var chunk = LumenMcCompat.getFullChunk(level, x >> 4, z >> 4);
                if (chunk == null) continue;
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
                if (y > eye.y + 12 || !level.isRainingAt(sample.set(x, y, z))) continue;
                // Close to a moving umbrella, leave every path to the swept collision solver.
                if (intersectsCanopy(x+0.5, z+0.5)) continue;
                y = Math.max(y, Mth.floor(eye.y) - 10);
                Vec3 base = bases[count];
                if (base == null || base.x != x+0.5 || base.y != y || base.z != z+0.5) {
                    bases[count] = new Vec3(x+0.5, y, z+0.5);
                    seeds[count] = mix(x * 0x9E3779B9 ^ z * 0x5BD1E995);
                }
                count++;
            }
        }
    }

    private static boolean intersectsCanopy(double x, double z) {
        if (MovingCanopies.ACTIVE.isEmpty()) return false;
        for (var cloth : MovingCanopies.ACTIVE.values()) {
            if (cloth.open < 0.08f) continue;
            Vec3 top = cloth.pose.crown();
            double r = cloth.pose.radius() + 0.71;
            if ((x-top.x)*(x-top.x) + (z-top.z)*(z-top.z) <= r*r) return true;
        }
        return false;
    }

    private static int mix(int value) {
        value ^= value >>> 16;
        value *= 0x7FEB352D;
        value ^= value >>> 15;
        value *= 0x846CA68B;
        return value ^ (value >>> 16);
    }

    int capacity() { return count * layers; }

    void emit(RainDropBatch batch) {
        for (int i = 0; i < count; ++i) {
            for (int j = 0; j < layers; ++j) {
                int seed = mix(seeds[i] + (j+1)*0x1B873593);
                float onset = j + (seed & 1023) / 1164f;
                if (strength <= onset) continue;
                float phase = (seed >>> 10 & 2047) / 2048f;
                float size = (seed >>> 21) / 2048f;
                float speed = 6.3f + size * 3.4f;
                batch.put(bases[i], 0.0023f + 0.0021f * size, speed, 5, strength, 16,
                        phase, onset, (mix(seed) >>> 8) / 16777216f);
            }
        }
    }
}

