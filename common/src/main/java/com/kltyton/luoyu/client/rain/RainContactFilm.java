package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.client.concurrent.VfxFrameExecutor;
import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sparse world-space contact graph shared by weather, garment drips and secondary impacts.
 * The only intake is a collision. The lattice is a neighbour index, never a placement grid.
 */
public final class RainContactFilm {
    public static final RainContactFilm INSTANCE = new RainContactFilm();
    private static final int MAX_CONTACTS = 4096;
    private static final int MAX_TRACES = 2048;
    private static final float DT = EntityWetnessPhysics.DT_SECONDS;
    private final ArrayList<RainSurfaceDrop> contacts = new ArrayList<>();
    private final ArrayList<Trace> trails = new ArrayList<>();
    private final int[] heads = new int[8192];
    private final int[] matches = new int[MAX_CONTACTS];
    private final VfxFrameExecutor.RangeTask search = this::findCandidates;
    private long revision;
    private ClientLevel world;
    private boolean eaveDrips;
    private boolean glassBeads;
    private boolean entities;

    public void clear() {
        contacts.clear();
        trails.clear();
        world = null;
        revision++;
    }

    long revision() { return revision; }

    int countGlass(AABB area, Direction side) {
        int count = 0;
        for (var cap : contacts) {
            if (cap.side == side && cap.support.transparent() && cap.volume > 0 && area.contains(cap.point)) count++;
        }
        return count;
    }

    int size(ClientLevel level) { return level == world ? contacts.size() + trails.size() : 0; }

    private boolean active(RainDropFlight source, RainSupport support, Direction side) {
        if (source != BlockRainRegion.INSTANCE.drops) return entities;
        return support.transparent() && side.getStepY() == 0 ? glassBeads : eaveDrips;
    }

    public void beginTick(ClientLevel level, boolean eaveDrips, boolean glassBeads, boolean garments, Vec3 eye) {
        if (level != world) {
            clear();
            world = level;
        }
        this.eaveDrips = eaveDrips;
        this.glassBeads = glassBeads;
        entities = garments;
        revision++;
        if (trails.isEmpty() && contacts.isEmpty()) return;
        for (int i = trails.size() - 1; i >= 0; --i) {
            Trace trail = trails.get(i);
            if (!active(trail.owner, trail.support, trail.side) || (trail.life -= DT) <= 0 || !trail.support.matches(level)
                    || trail.end.distanceToSqr(eye) > 324) remove(trails, i);
        }
        if (contacts.isEmpty()) return;
        for (int i = contacts.size() - 1; i >= 0; --i) {
            var c = contacts.get(i);
            if (!active(c.owner, c.support, c.side) || c.volume <= 0 || c.point.distanceToSqr(eye) > 324 || !c.support.matches(level)) {
                remove(contacts, i);
            } else {
                c.start();
            }
        }
        Arrays.fill(heads, -1);
        for (int i = 0; i < contacts.size(); ++i) {
            RainSurfaceDrop c = contacts.get(i);
            if (c.volume <= 0) continue;
            Vec3 p = c.point;
            int h = cell(p.x, p.y, p.z);
            c.next = heads[h];
            heads[h] = i;
        }
        // Workers read the completed index and tick-start positions only. The owner resolves
        // contested neighbours in the same insertion order as the incremental search.
        int count = contacts.size();
        var workers = VfxFrameExecutor.INSTANCE;
        int partitions = Math.min(workers.maximumWorkers(), Math.max(1, count / 512));
        workers.executeRanges(0, count, partitions, search);
        for (int i = 0; i < count; ++i) {
            int j = matches[i];
            if (j < 0) continue;
            RainSurfaceDrop c = contacts.get(i);
            if (contacts.get(j).paired) {
                j = findNeighbour(c, i);
                if (j < 0) continue;
            }
            RainSurfaceDrop b = contacts.get(j);
            if (c.volume >= b.volume) c.join(b);
            else b.join(c);
        }
        for (int i = 0; i < contacts.size(); ++i) contacts.get(i).advance(level, this);
    }

    private void findCandidates(int partition, int from, int to) {
        for (int i = from; i < to; i++) {
            RainSurfaceDrop c = contacts.get(i);
            matches[i] = c.volume > 0 ? findNeighbour(c, i) : -1;
        }
    }

    private static <T> void remove(ArrayList<T> list, int i) {
        T tail = list.remove(list.size() - 1);
        if (i < list.size()) list.set(i, tail);
    }

    private static int hash(int x, int y, int z) {
        return (x * 73856093 ^ y * 19349663 ^ z * 83492791) & 8191;
    }

    private static int cell(double x, double y, double z) {
        return hash(Mth.floor(x * 4), Mth.floor(y * 4), Mth.floor(z * 4));
    }

    private int findNeighbour(RainSurfaceDrop c, int index) {
        Vec3 p = c.before;
        double extent = c.width + 0.08;
        int x1 = Mth.floor((p.x + extent) * 4), y1 = Mth.floor((p.y + extent) * 4);
        int z1 = Mth.floor((p.z + extent) * 4);
        for (int x = Mth.floor((p.x - extent) * 4); x <= x1; x++) {
            for (int y = Mth.floor((p.y - extent) * 4); y <= y1; y++) {
                for (int z = Mth.floor((p.z - extent) * 4); z <= z1; z++) {
                    for (int j = heads[hash(x, y, z)]; j >= 0; j = contacts.get(j).next) {
                        if (j >= index) continue;
                        var b = contacts.get(j);
                        if (b.owner != c.owner || b.paired || c.side != b.side || c.hanging != b.hanging || b.volume <= 0) continue;
                        double reach = c.width + b.width;
                        if (p.distanceToSqr(b.point) > reach * reach) continue;
                        if (Math.abs(RainSupport.coord(p, c.side) - RainSupport.coord(b.point, c.side)) > 0.0002) continue;
                        if (c.hanging && Math.abs(p.y - b.point.y) > 0.0002) continue;
                        return j;
                    }
                }
            }
        }
        return -1;
    }

    void deposit(RainDropFlight source, ClientLevel level, BlockPos block, Direction face, Vec3 point,
                 float radius, float speed, float delay, boolean precipitation) {
        if (level != world || face == Direction.DOWN || contacts.size() >= MAX_CONTACTS) return;
        RainSupport support = RainSupport.at(level, block, point, face);
        if (support == null || !active(source, support, face)) return;
        // A wind sample may aim near a pane corner. Only the face actually hit
        // can receive rain. Keep independent sources (e.g. dripping plumbing) valid indoors.
        if (precipitation && support.transparent() && face.getStepY() == 0 && !support.facesRain(level, face)) return;
        if (support.transparent() && face.getStepY() == 0 && speed > 2.5f) {
            // Resolve a splash into a primary cap and satellites on this exact pane.
            // Debit only accepted satellites so truncation at a frame never loses water.
            float left = RainSurfaceDrop.cube(radius);
            var rng = ThreadLocalRandom.current();
            var box = support.box();
            int count = rng.nextInt(3, 9);
            for (int i = 0; i < count && contacts.size() < MAX_CONTACTS - 1; ++i) {
                double angle = rng.nextDouble(Math.PI * 2);
                double range = radius * rng.nextDouble(3.8, 25.0);
                double tangent = Math.sin(angle) * range;
                Vec3 p = point.add(tangent * face.getStepZ(), range * (Math.cos(angle) - 0.36),
                        tangent * face.getStepX());
                if (p.x < box.minX || p.x > box.maxX || p.y < box.minY || p.y > box.maxY
                        || p.z < box.minZ || p.z > box.maxZ) continue;
                float r = radius * (0.14f + rng.nextFloat() * 0.27f);
                left -= RainSurfaceDrop.cube(r);
                contacts.add(new RainSurfaceDrop(source, support, p, face, r, 0, delay));
            }
            radius = (float) Math.cbrt(left);
        }
        contacts.add(new RainSurfaceDrop(source, support, point, face, radius, speed, delay));
    }

    /** Locate another pin only on arrival at a free edge. No scan for airborne or resting water. */
    void pin(RainSurfaceDrop incoming) {
        for (int i = 0; i < contacts.size(); i++) {
            RainSurfaceDrop pin = contacts.get(i);
            if (pin == incoming || !pin.hanging || pin.owner != incoming.owner || pin.volume <= 0
                    || pin.side != incoming.side || pin.point.y != incoming.point.y
                    || pin.support.plane(pin.side) != incoming.support.plane(incoming.side)) continue;
            double reach = 0.014 + Math.min(0.041, pin.width + incoming.width);
            if (pin.point.distanceToSqr(incoming.point) > reach * reach) continue;
            pin.absorb(incoming.volume);
            incoming.volume = 0;
            return;
        }
    }

    void trace(RainSurfaceDrop cap, Vec3 start, Vec3 end) {
        if (start.distanceToSqr(end) < 1e-9) return;
        float width = Math.max(0.0012f, cap.width * (0.46f + 0.20f * cap.adhesion));
        float life = (2.6f + 2.1f * cap.adhesion) / cap.support.response();
        Trace last = cap.trail;
        if (last != null && last.life > 0 && last.support == cap.support && last.side == cap.side &&
                start.distanceToSqr(last.end) < 0.000001 && last.start.distanceToSqr(end) < 0.012) {
            last.end = end;
            last.life = life;
            last.width = (width + last.width) * 0.5f;
            return;
        }
        if (trails.size() == MAX_TRACES) return;
        cap.trail = new Trace(cap, start, end, width, life);
        trails.add(cap.trail);
    }

    /** Only tick endpoints are sent to the GPU. The shader interpolates volume, flight and wetted area. */
    void write(RainDropBatch batch) {
        for (int i = 0; i < trails.size(); ++i) {
            Trace t = trails.get(i);
            batch.segment(t.start, t.end, t.width, t.life / t.duration,
                    20 + t.side.get3DDataValue(), t.support.opticalResponse(t.side), 1.0f);
        }
        for (int i = 0; i < contacts.size(); ++i) {
            RainSurfaceDrop c = contacts.get(i);
            if (!c.hanging && c.side.getStepY() == 0 && c.support.transparent()) {
                // Preserve the actual face so back-side viewing compensates only the pane thickness.
                batch.segment(c.before, c.point, c.previous, c.volume, 6, c.support.opticalResponse(c.side),
                        c.side.get3DDataValue());
                continue;
            }
            batch.segment(c.before, c.point, c.previous, c.volume,
                    c.hanging ? 16 : 10 + c.side.get3DDataValue(), c.support.opticalResponse(c.side), c.age);
        }
    }

    static final class Trace {
        final RainDropFlight owner;
        final RainSupport support;
        final Direction side;
        final Vec3 start;
        final float duration;
        Vec3 end;
        float width, life;
        Trace(RainSurfaceDrop cap, Vec3 start, Vec3 end, float width, float life) {
            this.start = start;
            this.end = end;
            this.width = width;
            duration = this.life = life;
            owner = cap.owner;
            support = cap.support;
            side = cap.side;
        }
    }
}
