package com.kltyton.luoyu.client.rain;

import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Fixed-step attachment, release, free flight and impact for both garments and building edges. */
final class RainDropFlight {
    private static final float DT = EntityWetnessPhysics.DT_SECONDS;
    private static final double GRAVITY = 9.81;
    private static final int MAX_FALLING = 512;
    // Small showers can send a second drop down a nearby path, using the
    // same emission budget. The second trajectory still needs a fresh sky check.
    private Vec3 showerOrigin = Vec3.ZERO;
    private float showerRadius;
    private long showerTick = Long.MAX_VALUE;
    private int gustTicks;
    private double windX, windZ, gustX, gustZ;
    private float showerGain = 1, showerGoal = 1;
    private int showerLife;
    private int packet;
    // Localised gusts revisit a handful of exposed catchments. New drops still start in the sky.
    private final Vec3[] catchments = new Vec3[7];
    private final long[] expires = new long[catchments.length];
    private Vec3 packetTarget = Vec3.ZERO;
    private final RainImpactSpray spray = new RainImpactSpray();
    private float rainBudget;
    private final List<Bead> attached = new ArrayList<>();
    private final List<Drop> falling = new ArrayList<>(MAX_FALLING);

    static final class Bead {
        final float radius;
        final float rate;
        final float detained = ThreadLocalRandom.current().nextFloat() * 0.53f + 0.36f;
        Vec3 point = Vec3.ZERO;
        Vec3 previous = Vec3.ZERO;
        float volume;
        float previousVolume;
        float overflow;
        // Finite upstream store. During a dry interval it drains into the
        // attached tip, never generating additional volume.
        float upstream;
        int untilSurge = ThreadLocalRandom.current().nextInt(1, 10);
        float capacity = nextCapacity();
        float fullRadius;
        boolean released;
        boolean submerged;

        Bead(float radius, float rate) {
            this.radius = radius;
            this.rate = rate;
            fullRadius = radius * (float) Math.cbrt(capacity);
        }

        void immerse(Vec3 position) {
            point = previous = position;
            previousVolume = volume = upstream = overflow = 0.0f;
            untilSurge = 0;
            released = false;
            submerged = true;
        }

        private static float nextCapacity() {
            return 0.68f + ThreadLocalRandom.current().nextFloat() * 0.64f;
        }

        float receive(float net) {
            if (net <= 0.0f) {
                float releasedWater = Math.min(upstream, 0.075f);
                upstream -= releasedWater;
                untilSurge = 0;
                return net + releasedWater;
            }
            // Supply can be temporarily held by surface tension upstream.
            // Keep a slow trickle between packets, then shed the stored water.
            upstream += net * detained;
            float trickle = net * (1.0f - detained);
            if (--untilSurge <= 0) {
                untilSurge = ThreadLocalRandom.current().nextInt(2, 13);
                float pulse = upstream;
                upstream = 0.0f;
                return trickle + pulse;
            }
            return trickle;
        }
    }

    void clear() {
        attached.clear();
        falling.clear();
        spray.clear();
        packet = 0;
        for (int i = 0; i < catchments.length; i++) catchments[i] = null;
        rainBudget = 0;
        showerTick = Long.MAX_VALUE;
        gustTicks = showerLife = 0;
        showerGain = showerGoal = 1;
        windX = windZ = 0.0;
    }

    void beginTick(ClientLevel level, Entity context, int splashCount, boolean solidSplashes, boolean waterRipples, Vec3 eye) {
        spray.beginTick(splashCount, solidSplashes, waterRipples);
        attached.clear();
        // ArrayList compacts each survivor once, preserving collision and splash order.
        falling.removeIf(drop -> !drop.advance(level, context, spray, this, eye));
    }

    /** Emit only in rain-exposed columns and reserve capacity for slower roof drops. */
    void rain(ClientLevel level, Vec3 eye, float supply, float dropsPerSecond,
              List<BlockRainRegion.Target> targets, List<BlockRainRegion.Target> overhangs,
              List<BlockRainRegion.Target> windows, int range,
              boolean canopies, boolean eaveDrips, boolean glassBeads, boolean nearbyRain, boolean impacts) {
        if (supply <= 0 || dropsPerSecond <= 0) return;
        var random = ThreadLocalRandom.current();
        // Only defer already funded drops. The reserve is bounded and
        // comes out of the next burst, never from a dry frame.
        // A passing shower has dense pockets and lulls. Integrate the local rate once
        // per simulation tick so camera motion and render FPS do not drive precipitation.
        if (--showerLife <= 0) {
            showerLife = random.nextInt(5, 34);
            showerGoal = 0.52f + random.nextFloat() * 0.96f;
        }
        showerGain += 0.18f * (showerGoal - showerGain);
        rainBudget += supply * dropsPerSecond * DT * showerGain;
        int requested = (int) rainBudget;
        if (requested > 0 && random.nextFloat() < 0.38f) {
            requested -= random.nextInt(1, Math.min(requested, 3) + 1);
        }
        rainBudget -= requested;
        if (--gustTicks <= 0) {
            gustTicks = random.nextInt(13, 75);
            gustX = random.nextDouble(-0.18, 0.88);
            gustZ = random.nextDouble(-0.59, 0.34);
        }
        windX += (gustX - windX) * 0.10;
        windZ += (gustZ - windZ) * 0.10;
        long tick = level.getGameTime();
        for (int i = 0; i < requested && falling.size() < MAX_FALLING - 24; i++) {
            if (canopies && !MovingCanopies.ACTIVE.isEmpty() && random.nextFloat() < 0.22f) {
                int pick = random.nextInt(MovingCanopies.ACTIVE.size());
                boolean emitted = false;
                for (var c : MovingCanopies.ACTIVE.values()) {
                    if (pick-- != 0) continue;
                    if (c.open > 0.08 && c.pose.crown().distanceToSqr(eye) < range * range) {
                        Vec3 target = c.point(random.nextDouble(Math.PI * 2), Math.sqrt(random.nextDouble()));
                        emitted = incoming(level, target, 0.002f + random.nextFloat() * 0.0067f * supply,
                                2.1, windX, windZ);
                    }
                    break;
                }
                if (emitted) continue;
            }
            // Sheets have correlated trajectories, but every member must reach its
            // own endpoint. A sampled face never receives water from the emitter.
            // A thin pane has almost no top area. Sample a wind-driven trajectory towards
            // its exposed side, still requiring open sky and the ordinary first-hit ray test.
            if (glassBeads && !windows.isEmpty() && random.nextFloat() < 0.37f) {
                var window = windows.get((int) (random.nextDouble() * random.nextDouble() * windows.size()));
                Vec3 landing = window.aim(random, windX, windZ);
                var box = window.box();
                double dx = landing.x - (box.maxX + box.minX) * 0.5;
                double dz = landing.z - (box.maxZ + box.minZ) * 0.5;
                double nx = Math.abs(dx) > box.getXsize() * 0.5 - 0.0011 ? Math.signum(dx) : 0;
                double nz = nx == 0 ? Math.signum(dz) : 0;
                double gust = random.nextDouble(1.1, 2.35) + Math.max(0, -nx*windX - nz*windZ);
                float size = 0.0023f + supply * (0.0007f + random.nextFloat() * 0.0052f);
                if (landing.distanceToSqr(eye) < range * range
                        && incoming(level, landing, size, random.nextDouble(3.9, 6.3),
                        windX*(1-Math.abs(nx))-nx*gust, windZ*(1-Math.abs(nz))-nz*gust)) continue;
            }
            if ((eaveDrips || impacts) && !targets.isEmpty() && (packet > 0 || random.nextFloat() < 0.79f)) {
                if (packet == 0) {
                    double rank = random.nextDouble();
                    // Resolve exposed, thin silhouettes with a larger share of the same rain budget.
                    // This only chooses trajectories. Roofs, obstacles and entities still intercept them.
                    boolean edge = eaveDrips && !overhangs.isEmpty() && random.nextDouble() < 0.57 + 0.25 * supply;
                    var candidates = edge ? overhangs : targets;
                    // Short-lived patches of heavier rain travel between neighbouring overhangs.
                    // A diffuse fraction still feeds the rest of the exposed area.
                    int iTarget = edge && random.nextFloat() < 0.88f
                            ? (int) (rank * (0.58 + 0.42 * rank) * Math.min(7, candidates.size()))
                            : (int) (rank * rank * rank * candidates.size());
                    int index = random.nextInt(catchments.length);
                    Vec3 hot = catchments[index];
                    if (edge && hot != null && tick < expires[index] && hot.distanceToSqr(eye) < 31
                            && random.nextFloat() < 0.51f * supply) {
                        packetTarget = hot;
                    } else {
                        packetTarget = candidates.get(iTarget).aim(random, windX, windZ);
                        if (edge && (hot == null || tick >= expires[index] || hot.distanceToSqr(eye) >= 31)) {
                            catchments[index] = packetTarget;
                            expires[index] = tick + random.nextInt(16, 91);
                        }
                    }
                    packet = random.nextFloat() < 0.12f + 0.30f * supply ? random.nextInt(2, 6) : 1;
                }
                packet--;
                if (packetTarget.distanceToSqr(eye) < range * range) {
                    double jitter = packet > 0 ? 0.023 : 0.010;
                    Vec3 target = packetTarget.add(random.nextDouble(-jitter, jitter), 0,
                            random.nextDouble(-jitter, jitter));
                    // The number of arrivals is already proportional to supply. Scaling every
                    // radius by it as well starves a roof of liquid until the end of a storm.
                    // A sparse shower can contain a few appreciable drops, with larger ones
                    // becoming common as the rain builds. The same size flies and lands.
                    float quantile = random.nextFloat();
                    float size = 0.0021f + 0.0014f * supply
                            + quantile * (0.0056f + 0.0013f * supply)
                            * (quantile + (1.0f - quantile) * supply);
                    if (incoming(level, target, size, random.nextDouble(1.85, 3.65), windX, windZ)) continue;
                } else packet = 0;
            }
            if (!nearbyRain) continue;
            Vec3 point;
            float radius;
            if (tick >= showerTick && tick - showerTick < 3 && showerOrigin.distanceToSqr(eye) < 42.0) {
                showerTick = Long.MAX_VALUE;
                point = showerOrigin.add(random.nextDouble(-0.012, 0.012), random.nextDouble(-0.23, 0.21),
                        random.nextDouble(-0.012, 0.012));
                radius = showerRadius * (0.83f + random.nextFloat() * 0.27f);
            } else {
                double angle = random.nextDouble(2 * Math.PI);
                double area = random.nextDouble();
                double distance = 4.74 * Math.sqrt(area) * (0.55 + 0.45 * area);
                point = eye.add(distance * Math.cos(angle), 2.1 + random.nextDouble() * 1.8,
                        distance * Math.sin(angle));
                float weight = random.nextFloat();
                radius = 0.0018f + 0.0056f * weight * weight * supply;
            }
            if (!level.isRainingAt(BlockPos.containing(point.x, point.y, point.z))) continue;
            if ((showerTick == Long.MAX_VALUE || tick - showerTick >= 3) && random.nextFloat() < 0.23f * supply) {
                showerOrigin = point;
                showerRadius = radius;
                showerTick = tick + random.nextInt(2, 8);
            }
            falling.add(new Drop(point, radius, windX, windZ));
        }
    }

    /** Trace a real incoming segment above an exposed body, including any intervening roof. */
    void rainOn(ClientLevel level, Vec3 landing) {
        if (falling.size() >= MAX_FALLING - 24) return;
        var random = ThreadLocalRandom.current();
        incoming(level, landing, 0.0025f + random.nextFloat() * 0.0045f, 1.45, 0.0, 0.0);
    }

    private boolean incoming(ClientLevel level, Vec3 landing, float radius, double height, double wx, double wz) {
        var drop = new Drop(landing, radius, wx, wz);
        double duration = 2.0 * height / (Math.sqrt(drop.vy * drop.vy + 2.0 * height * GRAVITY) - drop.vy);
        drop.previous = drop.point = landing.add(-drop.vx * duration, height, -drop.vz * duration);
        if (!level.isRainingAt(BlockPos.containing(drop.point.x, drop.point.y, drop.point.z))) return false;
        falling.add(drop);
        return true;
    }

    boolean emit(Vec3 point, Vec3 velocity, float radius) {
        if (falling.size() >= MAX_FALLING - 24) return false;
        falling.add(new Drop(point, velocity, radius));
        return true;
    }

    /** Volumes use radius cubed, as in RainSurfaceDrop. Each slice follows the same ballistic path. */
    boolean pour(Vec3 source, float volume, float previous, double vx, double vz, float neck) {
        if (falling.size() >= MAX_FALLING) return false;
        var packet = new Drop(source, (float) Math.cbrt(volume), 1.0f, vx, vz);
        packet.nozzle = source;
        packet.leading = previous / volume;
        packet.neck = neck;
        falling.add(packet);
        return true;
    }

    boolean detach(Vec3 centre, float radius, float speed) {
        return detach(centre, radius, speed, 0, 0);
    }

    boolean detach(Vec3 centre, float radius, float speed, double vx, double vz) {
        if (falling.size() >= MAX_FALLING) return false;
        falling.add(new Drop(centre, radius, speed, vx, vz));
        return true;
    }

    /** Flow is normalized volume per second. The last attached tick owns the entire release interval. */
    void fill(Bead bead, Vec3 point, float flow) {
        if (bead.submerged) {
            // A single meniscus is carried across the waterline. No additional
            // volume is available until there is a fresh contact or rainfall.
            bead.submerged = false;
            bead.upstream = bead.capacity * 0.82f;
        }
        if (bead.released) {
            bead.capacity = Bead.nextCapacity();
            bead.fullRadius = bead.radius * (float) Math.cbrt(bead.capacity);
            bead.volume = 0.0f;
            bead.released = false;
        }
        bead.previous = bead.volume == 0.0f || bead.point.distanceToSqr(point) > 2.25 ? point : bead.point;
        bead.point = point;
        bead.previousVolume = bead.volume;
        float supplied = bead.volume + bead.overflow + bead.receive(flow * DT);
        bead.overflow = Math.max(0, supplied - bead.capacity);
        bead.volume = Mth.clamp(supplied, 0.0f, bead.capacity);
        if (bead.volume >= bead.capacity && falling.size() < MAX_FALLING) {
            falling.add(new Drop(bead));
            bead.released = true;
        }
        if (bead.previousVolume > 0.0f || bead.volume > 0.0f) attached.add(bead);
    }

    int capacity() {
        return attached.size() + falling.size() + spray.capacity();
    }

    void emit(RainDropBatch batch, boolean renderRain) {
        for (Bead bead : attached) {
            batch.segment(bead.previous, bead.point, bead.fullRadius,
                    bead.previousVolume / bead.capacity, 7, bead.volume / bead.capacity, 1);
        }
        for (Drop drop : falling) {
            if (drop.age == 0) continue;
            if (drop.nozzle != null) {
                // A packet spans exactly one emission interval. Retain its trailing edge after impact.
                batch.put(drop.nozzle, drop.radius, drop.neck, 19, drop.age - 1,
                        drop.leading, drop.vx, drop.point.y - drop.nozzle.y, drop.vz);
                continue;
            }
            if (drop.rain && !renderRain) continue;
            batch.segment(drop.previous, drop.point, drop.radius, (float) drop.vy,
                    drop.rain ? 9 : 17, drop.age - 1, drop.hit ? drop.hitTime : 2.0f);
        }
        spray.emit(batch);
    }

    private static final class Drop {
        final float radius;
        final double vx;
        final double vz;
        Vec3 point;
        Vec3 previous;
        Vec3 nozzle;
        float leading, neck;
        boolean tail;
        double vy = -0.13;
        int age;
        boolean hit;
        float hitTime;
        final boolean rain;

        Drop(Vec3 origin, Vec3 velocity, float size) {
            previous = point = origin;
            radius = size;
            rain = true;
            vx = velocity.x;
            vy = velocity.y;
            vz = velocity.z;
        }

        Drop(Vec3 origin, float size, double windX, double windZ) {
            rain = true;
            previous = point = origin;
            radius = size;
            var random = ThreadLocalRandom.current();
            double drag = 1.0 / (0.70 + 66.0 * size);
            vx = drag * (windX + random.nextDouble(-0.135, 0.135));
            vz = drag * (windZ + random.nextDouble(-0.135, 0.135));
            vy = -random.nextDouble(4.6, 5.4) - 410.0 * size;
        }

        Drop(Vec3 point, float size, float speed) {
            this(point, size, speed, 0, 0);
        }

        Drop(Vec3 point, float size, float speed, double vx, double vz) {
            rain = false;
            this.point = previous = point;
            radius = size;
            this.vx = vx;
            this.vz = vz;
            vy = -Math.max(0.13, speed * 0.42);
        }

        Drop(Bead bead) {
            rain = false;
            radius = bead.fullRadius;
            Vec3 motion = bead.point.subtract(bead.previous);
            // A tip keeps some of the motion of its parent. Clamp teleports and abrupt pose changes.
            double scale = 0.27 / Math.max(DT, motion.horizontalDistance() / 1.2);
            vx = motion.x * scale;
            vz = motion.z * scale;
            vy += Mth.clamp(motion.y * 0.20 / DT, -0.35, 0.12);
            previous = bead.point.add(0.0, -1.10 * radius, 0.0);
            point = previous;
        }

        boolean advance(ClientLevel level, Entity context, RainImpactSpray spray, RainDropFlight owner, Vec3 eye) {
            if (hit) {
                if (nozzle == null || tail) return false;
                tail = true;
                age++;
                return true;
            }
            // The renderer reaches zero opacity at 15 blocks. Never retire a visible
            // drop simply because its flight lasted more than a fixed number of ticks.
            if (age > 0 && point.distanceToSqr(eye) > 17.0 * 17.0) return false;
            age++;
            previous = point;
            Vec3 end = point.add(vx * DT, (vy - GRAVITY * DT * 0.5) * DT, vz * DT);
            vy -= GRAVITY * DT;
            // Ray-test the entire segment so droplets cannot tunnel through a slab or the water surface.
            var impact = level.clip(new ClipContext(point, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, context));
            if (rain || owner == BlockRainRegion.INSTANCE.drops) {
                double top = EntityRainRunoff.INSTANCE.firstContact(level, point, end);
                if (!MovingCanopies.ACTIVE.isEmpty()) {
                    double limit = impact.getType() == HitResult.Type.MISS ? 1.00001 :
                            point.distanceTo(impact.getLocation()) / Math.max(1e-8, point.distanceTo(end));
                    Vec3 canopy = MovingCanopies.intercept(point, end, top < 0 ? limit : Math.min(limit, top), radius);
                    if (canopy != null) {
                        hit = true;
                        hitTime = Mth.clamp((float) ((point.y-canopy.y) / (point.y-end.y)), 0.001f, 1.0f);
                        point = canopy;
                        spray.impact(point, radius, (float) -vy, false, hitTime);
                        return true;
                    }
                }
                if (top >= 0.0 && (impact.getType() == HitResult.Type.MISS || point.lerp(end, top).y > impact.getLocation().y)) {
                    hit = true;
                    hitTime = Math.max(0.001f, (float) top);
                    point = point.lerp(end, top);
                    EntityRainRunoff.INSTANCE.receiveContact(point, radius, hitTime);
                    spray.impact(point, radius, (float) (-vy - GRAVITY * DT * (1.0 - top)), false, hitTime);
                    return true;
                }
            }
            if (impact.getType() == HitResult.Type.MISS) {
                point = end;
                return true;
            }
            hit = true;
            hitTime = Mth.clamp((float) (point.distanceTo(impact.getLocation())
                    / Math.max(0.00001, point.distanceTo(end))), 0.001f, 1.0f);
            var face = impact.getDirection();
            point = RainSupport.offset(impact.getLocation(), face, 0.0004);
            if (face.getStepY() >= 0) {
                var pos = impact.getBlockPos();
                var fluid = level.getFluidState(pos);
                if (fluid.isEmpty() || fluid.is(FluidTags.WATER)) {
                    float speed = (float) Math.max(0.0, -vy - GRAVITY * DT * (1.0 - hitTime));
                    // For a waterlogged top slab the solid face is above the
                    // fluid. A solid impact must not create a floating ring.
                    boolean freeWater = !fluid.isEmpty()
                            && impact.getLocation().y <= pos.getY() + fluid.getHeight(level, pos) + 0.001;
                    if (!freeWater) RainContactFilm.INSTANCE.deposit(owner, level, pos, face, impact.getLocation(),
                            radius, speed, hitTime, rain);
                    if (face.getStepY() > 0) spray.impact(point, radius, speed, freeWater, hitTime);
                }
            }
            return true;
        }
    }
}
