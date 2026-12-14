package com.kltyton.luoyu.client.rain;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Travel from a measured collision to the nearest garment outlet, in the body's rotating frame. */
final class RainBodyFlow {
    // Eight trails in the fragment program. A ninth independent hit is absorbed into
    // the fibre store if all eight are still moving, never poured into another path.
    private static final int LANES = 8;
    private final Path[] paths = new Path[LANES];
    final float[] packets = new float[LANES * 8];
    final float[] delivered;
    private int length;

    RainBodyFlow(int outlets) {
        delivered = new float[outlets];
    }

    static Vec3 local(Entity entity, Vec3 p) {
        float yaw = (entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot()) * Mth.DEG_TO_RAD;
        double x = p.x - entity.getX(), z = p.z - entity.getZ();
        float c = Mth.cos(yaw), s = Mth.sin(yaw);
        return new Vec3(c * x + s * z, p.y - entity.getY(), -s * x + c * z);
    }

    void hit(Vec3 point, int outlet, float radius, float phase) {
        float water = RainSurfaceDrop.cube(radius);
        int resting = -1;
        for (int i = 0; i < length; ++i) {
            var p = paths[i];
            if (p.outlet == outlet && p.progress < 0.15f
                    && p.origin.distanceToSqr(point) < 6.25 * (radius + p.size) * (radius + p.size)) {
                p.origin = p.origin.lerp(point, water / (water + p.volume));
                p.volume += water;
                p.size = (float) Math.cbrt(p.volume);
                return;
            }
            if (p.volume == 0 && (resting < 0 || p.fade < paths[resting].fade)) resting = i;
        }
        if (length < LANES) resting = length++;
        if (resting >= 0) paths[resting] = new Path(point, outlet, radius, phase);
    }

    boolean advance(Entity entity, Vec3[] outlets) {
        Arrays.fill(delivered, 0);
        int n = 0;
        for (int i = 0; i < length; ++i) {
            var p = paths[i];
            if (p.volume == 0 && (p.fade -= p.drying) <= 0) continue;
            paths[n] = p;
            Vec3 target = local(entity, outlets[p.outlet]);
            float speed = Math.min(0.095f, 0.009f + p.size * 7.3f);
            p.age += 1;
            float distance = (float) Math.max(0.15, p.origin.distanceTo(target));
            p.progress = Math.min(1, p.progress + Math.min(1, p.age * 0.13f) * speed / distance);
            if (p.progress >= 1 && p.volume > 0) {
                delivered[p.outlet] += p.volume;
                p.volume = 0;
            }
            int j = n++ * 8;
            packets[j] = (float) p.origin.x;
            packets[j + 1] = (float) p.origin.y;
            packets[j + 2] = (float) p.origin.z;
            packets[j + 3] = p.fade * Math.min(1.0f, 0.20f + p.size * 118.0f);
            packets[j + 4] = (float) target.x;
            packets[j + 5] = (float) target.y;
            packets[j + 6] = (float) target.z;
            packets[j + 7] = p.progress;
        }
        if (n < LANES) packets[n * 8 + 3] = 0;
        length = n;
        return n > 0;
    }

    private static final class Path {
        Vec3 origin;
        final int outlet;
        final float drying = 1.0f / ThreadLocalRandom.current().nextInt(92, 173);
        float age, volume, size, progress;
        float fade = 1;
        Path(Vec3 point, int outlet, float size, float phase) {
            this.origin = point;
            this.outlet = outlet;
            this.volume = RainSurfaceDrop.cube(size);
            this.size = size;
            this.age = -phase;
        }
    }
}
