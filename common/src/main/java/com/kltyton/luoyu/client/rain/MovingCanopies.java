package com.kltyton.luoyu.client.rain;

import com.kltyton.luoyu.api.WaterCanopy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Moving radial catchments. A contact is stored relative to the cloth, not the player's world position. */
public final class MovingCanopies {
    static final LinkedHashMap<Long, Cloth> ACTIVE = new LinkedHashMap<>();
    private static final double TAU = Math.PI * 2;
    private static long tick;
    public static void clear() { ACTIVE.clear(); }
    public static void begin() { tick++; }
    public static void submit(WaterCanopy pose) {
        var cloth = ACTIVE.get(pose.key());
        if (cloth == null || !cloth.pose.model().equals(pose.model())
                || cloth.pose.crown().distanceToSqr(pose.crown()) > 16) {
            if (cloth == null && ACTIVE.size() >= 32) return;
            ACTIVE.put(pose.key(), new Cloth(pose));
        } else {
            cloth.previous = cloth.pose;
            cloth.pose = pose;
            cloth.seen = tick;
        }
    }

    public static void finish(boolean water) {
        if (ACTIVE.isEmpty()) return;
        ACTIVE.values().removeIf(c -> c.seen != tick);
        for (var cloth : ACTIVE.values()) cloth.step(water);
    }

    public static boolean sheltered(double x, double y, double z) {
        for (var c : ACTIVE.values()) {
            double h = c.height(x, z);
            if (h > y && h - y < 4.0) return true;
        }
        return false;
    }

    static Vec3 intercept(Vec3 a, Vec3 b, double limit, float radius) {
        if (ACTIVE.isEmpty() || b.y >= a.y) return null;
        Cloth nearest = null;
        for (var c : ACTIVE.values()) {
            if (c.open < 0.08 || b.y > c.pose.crown().y || a.y < c.pose.crown().y - 1.25) continue;
            double r = 0.041 + (c.pose.radius() - 0.041) * c.open;
            double x = a.x - c.pose.crown().x, z = a.z - c.pose.crown().z;
            double dx = b.x-a.x, dz = b.z-a.z;
            if (Math.abs(x) > r + Math.abs(dx) || Math.abs(z) > r + Math.abs(dz)) continue;
            if (a.y < c.height(a.x, a.z)) continue;
            // A slanting flight can cross the sheet and leave its footprint in the same tick.
            // Clip the segment to the hem plane before testing the sloped surface.
            double low = 0, high = Math.min(1, (a.y-c.pose.crown().y+c.sag(1)+1e-7)/(a.y-b.y));
            if (high <= 0) continue;
            if (a.y+(b.y-a.y)*high > c.height(a.x+dx*high, a.z+dz*high)) {
                double inside = Math.max(0, Math.min(high, -(dx*x+dz*z)/Math.max(1e-12, dx*dx+dz*dz)));
                if (!Double.isFinite(c.height(a.x+dx*inside, a.z+dz*inside))) continue;
                for (int i = 0; i < 10; i++) {
                    double t = (inside+high)*0.5;
                    if (Double.isFinite(c.height(a.x+dx*t, a.z+dz*t))) inside = t;
                    else high = t;
                }
                high = inside;
                if (a.y+(b.y-a.y)*high > c.height(a.x+dx*high, a.z+dz*high)) continue;
            }
            for (int i = 0; i < 9; i++) {
                double t = (low + high) * 0.5;
                if (a.y + (b.y-a.y)*t > c.height(a.x+(b.x-a.x)*t, a.z+(b.z-a.z)*t)) low = t;
                else high = t;
            }
            if (high < limit) {
                nearest = c;
                limit = high;
            }
        }
        if (nearest == null) return null;
        Vec3 hit = a.lerp(b, limit);
        nearest.receive(hit, radius);
        return hit;
    }

    static int count() {
        int total = 0;
        for (var c : ACTIVE.values()) total += c.beads.size();
        return total;
    }

    static void write(RainDropBatch batch) {
        for (var c : ACTIVE.values()) for (var drop : c.beads) {
            if (drop.f >= 1) {
                batch.segment(drop.before, drop.point, drop.previousVolume, drop.volume, 16, 1, 1);
            } else {
                batch.segment(drop.before, drop.point, drop.previousVolume, drop.volume, 6,
                        c.pose.permeability(), drop.texture);
            }
        }
    }

    static final class Cloth {
        WaterCanopy pose, previous;
        long seen = tick;
        float open, last, progress, wet;
        final ArrayList<Bead> beads = new ArrayList<>();

        Cloth(WaterCanopy pose) {
            this.pose = previous = pose;
            last = open = progress = pose.open() ? 1 : 0;
        }

        double radius(double theta) {
            if (pose.radialSegments() > 0) {
                double valley = 1 - Math.cos(theta * pose.panels());
                return (0.041 + (pose.radius() - 0.041) * open) * (1 - valley * pose.scallop());
            }
            double half = Math.PI / pose.panels();
            double local = theta - Math.floor(theta / (2 * half)) * (2 * half) - half;
            // Intersect a ray with a flat polygon edge, including the spaces between adjacent ribs.
            return (0.041 + (pose.radius() - 0.041) * open) * Math.cos(half) / Math.cos(local);
        }

        private double ribHeight(double f) {
            double dome = pose.radialSegments() > 0 ? f : f * (1 + Math.sqrt(0.10)) / (1 + Math.sqrt(1 - 0.9*f*f));
            return (0.88 + (pose.drop() - 0.88) * open) * f * (1 - pose.curvature() * open * (1-dome));
        }

        double sag(double f) {
            if (pose.radialSegments() > 0) {
                double step = 0.945 / pose.radialSegments();
                double i = Math.max(0, Math.min(pose.radialSegments()-1, Math.floor((f-0.055)/step)));
                double start = 0.055 + i*step;
                return Mth.lerp(Math.max(0, (f-start)/step), ribHeight(start), ribHeight(start+step));
            }
            // Linear interpolation within the actual planar bands of the deployed mesh.
            double start = f <= 0.48 ? 0.044 : f <= 0.80 ? 0.48 : 0.80;
            double end = f <= 0.48 ? 0.48 : f <= 0.80 ? 0.80 : 1;
            return Mth.lerp(Math.max(0, (f-start)/(end-start)), ribHeight(start), ribHeight(end));
        }

        double height(double x, double z) {
            double dx = x - pose.crown().x, dz = z - pose.crown().z;
            double f = Math.sqrt(dx*dx + dz*dz) / radius(Math.atan2(dz,dx) - pose.yaw());
            return f > 1 || open < 0.08 ? Double.NEGATIVE_INFINITY : pose.crown().y - sag(f);
        }

        Vec3 point(double theta, double f) {
            double a = theta + pose.yaw(), r = radius(theta) * f;
            return pose.crown().add(r*Math.cos(a), -sag(f) + (f >= 1 ? -0.006 : 0.005), r*Math.sin(a));
        }

        void receive(Vec3 hit, float size) {
            double dx = hit.x - pose.crown().x, dz = hit.z - pose.crown().z;
            double theta = Math.atan2(dz, dx) - pose.yaw();
            double f = Math.min(1.0, Math.hypot(dx,dz) / radius(theta));
            float v = RainSurfaceDrop.cube(size) * (1 - pose.permeability());
            if (v <= 0) return;
            wet = Math.min(1, wet + v * 18300);
            // Keep this water in polar material coordinates, including while walking and folding.
            var rng = ThreadLocalRandom.current();
            int satellites = rng.nextInt(2, 6);
            for (int j = 0; j < satellites && beads.size() < 511; j++) {
                double a = theta + rng.nextDouble(-0.084, 0.084) / Math.max(f, 0.18);
                double p = f + rng.nextDouble(-0.042, 0.095);
                if (p < 0.055 || p > 0.995) continue;
                float small = v * (0.012f + rng.nextFloat() * 0.062f);
                beads.add(new Bead(a, p, small, point(a, p)));
                v -= small;
            }
            for (var bead : beads) {
                if (bead.point.distanceToSqr(hit) < 0.00022) {
                    bead.volume += v;
                    return;
                }
            }
            if (beads.size() < 512) beads.add(new Bead(theta, f, v, hit));
            else {
                Bead nearest = beads.get(0);
                for (var b : beads) if (b.point.distanceToSqr(hit) < nearest.point.distanceToSqr(hit)) nearest = b;
                nearest.volume += v;
            }
        }

        void step(boolean water) {
            last = open;
            progress = Mth.clamp(progress + (pose.open() ? 0.096f : -0.079f), 0, 1);
            open = progress * progress * (3 - 2 * progress);
            wet = Math.max(0, wet - 0.003f);
            if (!water) {
                beads.clear();
                return;
            }
            for (int i = beads.size()-1; i >= 0; i--) {
                Bead b = beads.get(i);
                b.before = b.point;
                b.previousVolume = b.volume;
                b.volume -= (0.55e-10f + b.volume * 0.0012f) * (1 + 3.0f * pose.permeability());
                double slit = TAU / pose.panels();
                double target = Math.rint(b.angle / slit) * slit;
                double drive = b.volume / b.hold + (1-open) * 2.5 + b.f*b.f*0.24;
                double step = Math.min(0.089, Math.max(0, drive - (b.moving ? 0.18 : 0.49)) * 0.036);
                b.moving = step > 0;
                if (b.moving && b.f < 1 && beads.size() < 512 && ThreadLocalRandom.current().nextDouble() < step*4.2) {
                    float left = b.volume * 0.023f;
                    beads.add(new Bead(b.angle, b.f, left, b.point));
                    b.volume -= left;
                }
                b.f = Math.min(1, b.f + step);
                b.angle += (target - b.angle) * Math.min(0.43, step * 6.3 * b.f);
                b.point = point(b.angle, b.f);
                if (b.volume <= 0) { beads.remove(i); continue; }
                if (b.f < 1 && !b.moving) continue;
                // Only mobile beads sweep the path. Small caps stay pinned until a neighbour reaches them.
                if (b.f < 1) {
                    for (int j = 0; j < i; j++) {
                        Bead other = beads.get(j);
                        if (other.f < 1 && other.point.distanceToSqr(b.point) < 0.00052) {
                            b.volume += other.volume;
                            other.volume = 0;
                        }
                    }
                    continue;
                }
                boolean joined = false;
                for (int j = 0; j < i; j++) {
                    Bead other = beads.get(j);
                    if (other.f >= 1 && other.point.distanceToSqr(b.point) < 0.0016) {
                        other.volume += b.volume;
                        joined = true;
                        break;
                    }
                }
                if (joined) { beads.remove(i); continue; }
                if (b.volume > b.hold || open < 0.12) {
                    float v = Math.min(b.volume, RainSurfaceDrop.cube(0.011f));
                    if (BlockRainRegion.INSTANCE.drops.detach(b.point, (float) Math.cbrt(v), 0.52f)) {
                        b.volume -= v;
                        if (b.volume <= 0) beads.remove(i);
                    }
                }
            }
        }
    }

    private static final class Bead {
        double angle, f;
        float volume, previousVolume;
        final float texture = ThreadLocalRandom.current().nextFloat();
        boolean moving;
        final float hold = RainSurfaceDrop.cube(ThreadLocalRandom.current().nextFloat() * 0.003f + 0.0046f);
        Vec3 before, point;

        Bead(double theta, double f, float volume, Vec3 at) {
            angle = theta;
            this.f = f;
            this.volume = previousVolume = volume;
            point = before = at;
        }
    }
}
