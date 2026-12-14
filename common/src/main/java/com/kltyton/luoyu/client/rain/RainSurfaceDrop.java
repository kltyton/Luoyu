package com.kltyton.luoyu.client.rain;

import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One finite volume, from impact through pinning, surface runoff and detachment. */
final class RainSurfaceDrop {
    private static final float DT = EntityWetnessPhysics.DT_SECONDS;
    private static final double EPS = RainSupport.EPS;
    final RainDropFlight owner;
    RainSupport support;
    Direction side;
    Vec3 point, before;
    float volume, previous, width;
    float age;
    float speed;
    final float adhesion;
    final float threshold;
    private final float loss;
    private float dwell;
    private float neck;
    private float quiet;
    private float interval;
    private int trainLength;
    private float tension;
    private float releaseBias;
    private int consecutive;
    private int arrivals;
    private float fresh;
    private float pulse;
    private float lastPacket;
    private double outletX, outletZ;
    private double bend;
    private int retry;
    private double travel;
    boolean hanging;
    RainContactFilm.Trace trail;
    int next;
    boolean paired;

    RainSurfaceDrop(RainDropFlight owner, RainSupport support, Vec3 hit, Direction side,
                    float radius, float speed, float delay) {
        this.owner = owner;
        this.support = support;
        point = before = hit;
        this.side = side;
        this.volume = cube(radius);
        age = -delay;
        var random = ThreadLocalRandom.current();
        adhesion = random.nextFloat() * 0.56f + 0.75f;
        threshold = cube(0.0062f * adhesion / (0.54f + 0.55f * support.response()));
        loss = volume / (((support.transparent() ? 13.5f : 3.5f) + radius * 1020.0f) * support.response() * adhesion);
        this.speed = support.transparent() && volume < threshold * 0.45f ? 0 : Math.min(0.23f, speed * 0.026f);
        bend = random.nextDouble(-0.12, 0.12);
    }

    static float cube(float r) { return r * r * r; }

    void start() {
        paired = false;
        age++;
        before = point;
        previous = volume;
        volume = Math.max(0, volume - loss * DT);
        float settle = Math.min(1.0f, age * 0.071f);
        width = (float) Math.cbrt(volume) * (hanging ? 1.0f : 1.06f + 1.43f * settle * (2.0f - settle));
    }

    /** Surface tension drains the smaller cap into the larger one over several ticks. */
    void join(RainSurfaceDrop small) {
        paired = small.paired = true;
        float sum = volume + small.volume;
        double part = small.volume / sum;
        Vec3 centre = point.lerp(small.point, part);
        float take = Math.min(small.volume, Math.max(0.32f * small.volume, 0.088f * sum));
        float fraction = take / small.volume;
        speed += (small.speed - speed) * (take / (volume + take));
        // Keep the large pin in its shape, even when the liquid spans a block seam.
        if (!hanging) {
            Vec3 pull = point.lerp(centre, 0.43 * fraction);
            var b = support.box();
            point = new Vec3(Mth.clamp(pull.x, b.minX, b.maxX), Mth.clamp(pull.y, b.minY, b.maxY),
                    Mth.clamp(pull.z, b.minZ, b.maxZ));
        }
        small.point = small.point.lerp(centre, fraction * 0.81);
        absorb(take);
        small.volume -= take;
    }

    void absorb(float addition) {
        volume += addition;
        if (hanging) fresh += addition;
    }

    private void discharge() {
        var rng = ThreadLocalRandom.current();
        if (trainLength == 0) {
            // A lip keeps its own contact angle over several releases. Resample only after drying.
            trainLength = rng.nextInt(3, 7);
            interval = adhesion * (0.13f + 0.25f * rng.nextFloat());
            tension = 0.74f + 0.53f * rng.nextFloat();
            releaseBias = 0.91f;
        }
        float hold = cube(0.00628f) * adhesion * tension;
        // The reservoir, recent inflow and history of actual pinch-offs are independent.
        // A large first impact must still fall as individual drops.
        pulse = pulse * (0.895f + 0.022f*adhesion) + fresh;
        quiet += DT;
        if (fresh > 0.065f * hold) {
            quiet = 0;
            arrivals = Math.min(32, arrivals + 1);
        }
        fresh = 0;
        if (quiet > 1.25f) arrivals = 0;
        if (dwell > 0.82f * tension) consecutive = 0;
        float replenished = Mth.clamp((pulse / hold - 0.41f) * 0.64f, 0, 1);
        float loaded = Mth.clamp((volume / hold - 0.36f) * 0.73f, 0, 1);
        // Individual tips need a history of pinch-offs before they can sustain a
        // ligament. Let successive drops close the gaps gradually. A stalled tip
        // has to rebuild that history, even if it holds a large stationary bead.
        float cadence = Mth.clamp((consecutive - trainLength + 1) / 3.0f, 0, 1);
        float recent = Mth.clamp(1.65f - quiet / (0.53f * adhesion), 0, 1);
        float drive = arrivals >= 2 ? replenished * loaded * recent * cadence : 0;
        // Correlated changes in flux, including short pauses between surges. Never vary
        // the position of an already released parcel or re-roll a frame in the shader.
        releaseBias = Mth.clamp(0.78f*releaseBias + 0.22f*(0.36f + 1.17f*rng.nextFloat()), 0.46f, 1.27f);
        neck += Mth.clamp(Math.min(1, drive * releaseBias) - neck, -DT * 1.34f, DT * (0.92f / adhesion));
        if (neck > 0.08f && volume > hold * 0.24f) {
            // Disconnected lancets first. Each packet carries the neck opening at release,
            // so later inflow can never turn the entire falling column solid in one frame.
            float packet = Math.min(volume, Math.max(hold * 0.061f, volume * (0.036f + 0.081f * neck) * releaseBias));
            if (owner.pour(RainSupport.offset(point, side, EPS * 3), packet, lastPacket, outletX, outletZ, neck)) {
                volume -= packet;
                lastPacket = packet;
                dwell = 0;
                // A replenished short burst can lengthen. Do not count every
                // simulation slice as another independently arriving drop.
                if (quiet == 0) consecutive = Math.min(12, consecutive + 1);
            } else lastPacket = 0;
            return;
        }
        lastPacket = 0;
        if (volume < hold * 0.76f || dwell < interval) return;
        if (consecutive == 0) {
            double drift = Mth.clamp(bend * 0.54, -0.11, 0.11);
            double outward = 0.021 + Math.min(0.14, speed * 0.18);
            outletX = side.getStepX() * outward + side.getStepZ() * drift;
            outletZ = side.getStepZ() * outward - side.getStepX() * drift;
        }
        float released = Math.min(volume * 0.86f, hold * (0.48f + rng.nextFloat() * 0.39f));
        float radius = (float) Math.cbrt(released);
        Vec3 centre = RainSupport.offset(point, side, EPS * 3).add(0, -1.10 * radius, 0);
        double spread = 0.012 + 0.008 * adhesion;
        if (owner.detach(centre, radius, 0.42f + rng.nextFloat() * 0.54f,
                outletX + rng.nextDouble(-spread, spread), outletZ + rng.nextDouble(-spread, spread))) {
            volume -= released;
            previous = volume;
            dwell = 0;
            consecutive = Math.min(12, consecutive + 1);
            interval = (0.061f + 0.24f / (1 + consecutive * 0.63f + loaded)) * adhesion
                    * (0.43f + rng.nextFloat() * 0.96f);
            // Capillary recoil sometimes holds the next pendant, sometimes sheds a close follower.
            if (rng.nextFloat() < 0.17f * tension) interval *= (1.3f + 1.24f*rng.nextFloat());
            else if (loaded > 0.51f && rng.nextFloat() < 0.42f) interval *= 0.51f;
        }
    }

    void advance(ClientLevel level, RainContactFilm film) {
        if (volume <= 0 || (paired && !hanging)) return;
        if (hanging) {
            dwell += DT;
            discharge();
        } else if (side == Direction.UP) {
            spread(level, film);
        } else {
            slide(level, film);
        }
    }

    private void spread(ClientLevel level, RainContactFilm film) {
        if (retry > 0 && --retry > 0) return;
        Direction edge = support.rim(point);
        // Water on the top of a thin pane must not roll over into a dry room.
        if (support.transparent() && !support.facesRain(level, edge)) {
            retry = 12;
            return;
        }
        double gap = Math.abs(support.plane(edge) - RainSupport.coord(point, edge));
        // Once depinned, a thicker film can reach a free edge beyond its resting footprint.
        double reach = width * (1.12 + Math.min(3.6, volume / threshold * 1.7));
        if (gap > reach || volume < threshold * 0.33f || age < 3) return;
        Vec3 lip = RainSupport.offset(point, edge, gap);
        var neighbour = RainSupport.beyond(level, RainSupport.offset(lip, edge, EPS * 2), Direction.UP);
        if (neighbour != null) {
            // A coplanar neighbour is not a cliff. Allow merging across it but never shed here.
            retry = 12;
            return;
        }
        double step = Math.min(gap, DT * (0.078 + 0.18 * Math.min(1.5, volume / threshold)));
        if (gap > step + EPS) {
            point = RainSupport.offset(point, edge, step);
            film.trace(this, before, point);
            return;
        }
        film.trace(this, before, lip);
        point = before = lip;
        side = edge;
        speed = Math.max(0.057f, speed * 0.37f);
    }

    private void slide(ClientLevel level, RainContactFilm film) {
        // Hysteresis: a drop in motion is easier to keep moving than to dislodge.
        float load = volume / threshold;
        float pin = speed < 0.028f ? 0.45f : 0.23f;
        float desired = Mth.clamp((load - pin) * 0.42f * support.response(), 0, 0.88f);
        if (age < 3) desired = 0;
        speed += (desired - speed) * (desired > speed ? 0.19f : 0.34f);
        if (speed < 0.004f) return;
        var b = support.box();
        double down = Math.min(speed * DT, Math.max(0, point.y - b.minY));
        travel -= down;
        if (travel <= 0) {
            var rng = ThreadLocalRandom.current();
            travel = rng.nextDouble(0.045, 0.24);
            bend = bend * 0.41 + rng.nextDouble(-0.105, 0.105);
        }
        double x = point.x, z = point.z;
        // Independent impacts follow the same local low point on a run of wet material.
        // Integrate lateral travel, never snap a drop to an outlet.
        boolean alongX = side.getStepX() == 0;
        double lateral = alongX ? x : z;
        double a = alongX ? b.minX : b.minZ;
        double end = alongX ? b.maxX : b.maxZ;
        double groove = support.channel(side, lateral);
        double pull = Mth.clamp((support.transparent() ? 2.35 : 5.8) * (groove - lateral), -0.53, 0.53);
        double drift = down * (bend + pull * Mth.clamp(load * 1.45, 0.0, 1.0));
        if (end - a > 2 * EPS) lateral = Mth.clamp(lateral + drift, a + EPS, end - EPS);
        if (alongX) x = lateral;
        else z = lateral;
        point = new Vec3(x, point.y - down, z);
        if (down > 0.0002) film.trace(this, before, point);
        if (point.y > b.minY + EPS) return;
        // Step below this constituent, independently checking the outside and the back of the sheet.
        Vec3 foot = new Vec3(point.x, b.minY, point.z);
        Vec3 outside = RainSupport.offset(foot, side, EPS * 2);
        var ledge = RainSupport.beyond(level, outside, Direction.UP);
        if (ledge != null && Math.abs(ledge.box().maxY - foot.y) < EPS) {
            support = ledge;
            side = Direction.UP;
            point = before = outside;
            speed = 0;
            return;
        }
        var below = RainSupport.beyond(level, foot.add(0, -EPS * 2, 0), side);
        if (below != null && Math.abs(below.plane(side) - RainSupport.coord(foot, side)) < EPS) {
            support = below;
            point = foot;
            return;
        }
        point = foot;
        hanging = true;
        film.pin(this);
    }
}
