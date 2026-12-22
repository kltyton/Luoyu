package com.kltyton.luoyu.client.rain;

import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Short ballistic crowns. Daughter drops cannot recursively generate more impacts. */
final class RainImpactSpray {
    private static final int MAX_CROWNS = 36;
    private static final float DT = EntityWetnessPhysics.DT_SECONDS;
    private final ArrayList<Crown> crowns = new ArrayList<>();
    private int limit;
    private boolean solidSplashes = true;
    private boolean waterRipples = true;

    void clear() { crowns.clear(); }

    void beginTick(int splashCount, boolean solidSplashes, boolean waterRipples) {
        limit = splashCount;
        this.solidSplashes = solidSplashes;
        this.waterRipples = waterRipples;
        for (int i = crowns.size() - 1; i >= 0; --i) {
            Crown crown = crowns.get(i);
            if ((crown.water ? !waterRipples : !solidSplashes) || (++crown.age - crown.delay) * DT >= crown.lifetime) {
                crowns.remove(i);
            }
        }
    }

    void impact(Vec3 point, float radius, float speed, boolean water, float delay) {
        if (limit == 0 || (water ? !waterRipples : !solidSplashes) || crowns.size() >= MAX_CROWNS || speed < 0.7f) return;
        // A large, slower eave drop displaces more water than a fine streak.
        float size = Mth.clamp((radius - 0.0018f) * 150.0f, 0.0f, 1.0f);
        float energy = Mth.clamp(speed * (0.084f + 0.068f * size), 0.0f, 1.0f);
        var random = ThreadLocalRandom.current();
        float scatter = 0.43f + 0.79f * random.nextFloat();
        int count = Math.min(limit, 1 + (int) (scatter * energy * limit));
        crowns.add(new Crown(point, radius, energy, water, delay, count));
    }

    int capacity() {
        int result = 0;
        for (Crown crown : crowns) result += crown.velocity.length + (crown.water ? 1 : 0);
        return result;
    }

    void emit(RainDropBatch batch) {
        for (Crown crown : crowns) {
            float seconds = (crown.age - crown.delay) * DT;
            if (crown.water) {
                batch.put(crown.point, crown.spread, crown.energy, 8, seconds, crown.lifetime,
                        crown.orientation, 0.0, 0.0);
            }
            for (int i = 0; i < crown.velocity.length; i++) {
                var v = crown.velocity[i];
                float start = crown.water && i == 0 ? seconds - crown.rebound : seconds;
                batch.put(crown.point, crown.radii[i], 0, 18, start, crown.lifetime, v.x, v.y, v.z);
            }
        }
    }

    private static final class Crown {
        final Vec3 point;
        final float energy;
        final boolean water;
        final float delay;
        final float lifetime;
        final float rebound;
        final float spread;
        final float orientation;
        final Vec3[] velocity;
        final float[] radii;
        int age;

        Crown(Vec3 point, float radius, float energy, boolean water, float delay, int count) {
            this.point = point;
            this.energy = energy;
            this.water = water;
            this.delay = delay;
            var rng = ThreadLocalRandom.current();
            rebound = water ? 0.035f + 0.036f * rng.nextFloat() : 0;
            lifetime = water ? 0.36f + 0.23f * energy + 0.13f * rng.nextFloat() : 0.30f;
            spread = (0.087f + energy * 0.175f) * (0.82f + 0.36f * rng.nextFloat());
            orientation = rng.nextFloat() * 6.2831853f;
            velocity = new Vec3[count];
            radii = new float[count];
            double offset = orientation;
            for (int i = 0; i < count; i++) {
                double angle = offset + (i + rng.nextDouble() * 0.83) * (Math.PI * 2 / count);
                double speed = (0.27 + 0.65 * energy) * (0.50 + 0.50 * rng.nextDouble());
                double lift = (0.38 + 1.02 * energy) * (0.51 + 0.49 * rng.nextDouble());
                boolean jet = water && i == 0;
                if (jet) {
                    speed *= 0.085;
                    lift = (0.48 + 0.79 * energy) * (0.81 + rng.nextDouble() * 0.35);
                }
                velocity[i] = new Vec3(Math.cos(angle) * speed, lift, Math.sin(angle) * speed);
                radii[i] = radius * (jet ? 0.72f : 0.21f + 0.18f * rng.nextFloat());
            }
        }
    }
}
