package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.api.client.attachment.VfxBoneSocketRegistry;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceProfile;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceProfile.RainOutlet;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceState;
import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import com.kltyton.luoyu.client.wetness.EntityWetnessTracker;
import com.kltyton.lumenfx.host.LumenMcCompat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Tracks attached drop volumes and the short world-space flight after release. */
public final class EntityRainRunoff {
    public static final EntityRainRunoff INSTANCE = new EntityRainRunoff();

    private static final double MAX_DISTANCE_SQ = 15.0 * 15.0;
    private static final int MAX_SOURCES = 48;
    private static final int STALE_TICKS = 8;
    private static final List<RainOutlet> UPRIGHT = List.of(
            new RainOutlet(-0.59f, 0.50f, 0.08f, null), new RainOutlet(0.59f, 0.50f, 0.08f, null));
    private static final List<RainOutlet> WIDE = List.of(
            new RainOutlet(-0.44f, 0.35f, 0.13f, null), new RainOutlet(0.44f, 0.35f, 0.13f, null));

    private final Map<Integer, Source> sources = new LinkedHashMap<>();
    final RainDropFlight drops = new RainDropFlight();
    private @Nullable ClientLevel level;
    private long tick;
    private final AABB[] rainTargets = new AABB[MAX_SOURCES];
    private final Source[] catchers = new Source[MAX_SOURCES];
    private int targetCount;
    private @Nullable Source recipient;
    private static final float[] AUTHORED = new float[64];
    static { AUTHORED[3] = -1; }

    /** Body-local wet tracks for programmable material passes. */
    public float[] contactPaths(int entityId) {
        Source source = sources.get(entityId);
        return source == null || source.authored ? AUTHORED : source.flow.packets;
    }

    public void observe(ClientLevel world, Entity entity, EntitySurfaceProfile profile, EntitySurfaceState state) {
        if (world != level || state.distanceToCameraSq() > MAX_DISTANCE_SQ
                || !profile.wetnessEnabled() || profile.dropletStrength() <= 0.0f) return;
        float sky = EntityWetnessTracker.skyExposure(entity);
        Source source = sources.get(entity.getId());
        if (source == null || source.entity != entity) {
            if (sources.size() >= MAX_SOURCES || (sky <= 0 && state.dropletActivity() < 0.25f && state.submersion() <= 0.01f)) return;
            source = new Source(entity, profile);
            sources.put(entity.getId(), source);
        }
        // Choose the texture once per tick. A second, lower priority render layer must
        // not restart the growing drops of the winning profile on every frame.
        if (source.seenTick == tick && source.selected != profile
                && source.selected.priority() >= profile.priority()) return;
        source.selected = profile;
        source.seenTick = tick;
        source.activity = state.dropletActivity();
        source.authored = EntityWetnessTracker.authoredRain(entity);
        source.feed = source.authored ? state.rainExposure() : sky;
        source.submersion = state.submersion();
    }

    public void tick(@Nullable ClientLevel world, boolean enabled, int splashCount, boolean solidSplashes, boolean waterRipples) {
        if (!enabled || world == null) {
            if (level != null) clear();
            return;
        }
        if (level != world) {
            clear();
            level = world;
        }
        tick++;
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) {
            drops.clear();
            return;
        }
        resetTargets();
        for (Source source : sources.values()) {
            Entity entity = source.entity;
            if (entity.isRemoved() || entity.isSpectator() || tick - source.seenTick > STALE_TICKS) continue;
            if (source.authored) continue;
            catchers[targetCount] = source;
            rainTargets[targetCount++] = entity.getBoundingBox();
        }
        drops.beginTick(world, camera, splashCount, solidSplashes, waterRipples, LumenMcCompat.mainCameraPosition());
        var entries = sources.values().iterator();
        while (entries.hasNext()) {
            Source source = entries.next();
            if (source.entity.isRemoved() || tick - source.seenTick > STALE_TICKS) {
                entries.remove();
                continue;
            }
            if (source.profile != source.selected) {
                if (!source.profile.runoffOutlets().equals(source.selected.runoffOutlets())) {
                    source.setup(source.selected);
                }
                source.profile = source.selected;
            }
            if (!updateOutlets(world, source)) entries.remove();
        }
    }

    private void resetTargets() {
        recipient = null;
        for (int i = 0; i < targetCount; ++i) catchers[i] = null;
        targetCount = 0;
    }

    /** Return only a candidate. Flight compares it with the nearest solid/fluid before committing. */
    double firstContact(ClientLevel world, Vec3 start, Vec3 end) {
        recipient = null;
        if (world != level || start.y <= end.y) return -1;
        double nearest = 2;
        for (int i = 0; i < targetCount; i++) {
            AABB b = rainTargets[i];
            if (start.y < b.minY || end.y > b.maxY || Math.max(start.x, end.x) < b.minX
                    || Math.min(start.x, end.x) > b.maxX || Math.max(start.z, end.z) < b.minZ
                    || Math.min(start.z, end.z) > b.maxZ) continue;
            Vec3 entry = b.clip(start, end).orElse(null);
            if (entry == null) continue;
            double t = (start.y - entry.y) / (start.y - end.y);
            if (t < nearest) {
                nearest = t;
                recipient = catchers[i];
            }
        }
        return nearest <= 1.0 ? nearest : -1.0;
    }

    void receiveContact(Vec3 point, float radius, float phase) {
        Source s = recipient;
        if (s == null) return;
        EntityWetnessTracker.collectContact(s.entity, radius);
        int outlet = 0;
        double shortest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < s.origins.size(); i++) {
            double d = point.distanceToSqr(worldPosition(s.entity, s.origins.get(i)));
            if (d < shortest) {
                shortest = d;
                outlet = i;
            }
        }
        s.flow.hit(RainBodyFlow.local(s.entity, point), outlet, radius, phase);
    }

    private boolean updateOutlets(ClientLevel world, Source source) {
        Entity entity = source.entity;
        float feed = source.authored ? EntityWetnessTracker.incidentRain(entity, source.feed)
                : EntityWetnessTracker.skyExposure(entity);
        float strength = Math.min(1.25f, source.profile.dropletStrength());
        for (int i = 0; i < source.positions.length; ++i) {
            source.positions[i] = worldPosition(entity, source.origins.get(i));
        }
        boolean attached = source.flow.advance(entity, source.positions);
        for (int i = 0; i < source.outlets.length; i++) {
            var bead = source.outlets[i];
            float flow = source.authored
                    ? EntityWetnessPhysics.runoffRate(source.activity, feed, strength * bead.rate)
                    : source.flow.delivered[i] / (RainSurfaceDrop.cube(bead.radius) * EntityWetnessPhysics.DT_SECONDS)
                    - (1.0f - feed) * 0.105f;
            if (flow <= 0.0f && bead.volume <= 0.0f && bead.upstream == 0.0f
                    && !bead.released && !bead.submerged && source.submersion <= 0.0f) continue;
            Vec3 point = source.positions[i];
            if (source.submersion > 0.0f && point.y <= entity.getY() + source.submersion * entity.getBbHeight()) {
                bead.immerse(point);
                continue;
            }
            drops.fill(bead, point, flow);
            attached |= bead.volume > 0.0f || bead.released || bead.upstream > 0;
        }
        var random = ThreadLocalRandom.current();
        // Aim a near-rain segment here. A moving body may leave the column
        // before it arrives, in which case the drop continues to the ground.
        if (!source.authored && feed > 0 && random.nextFloat() < feed * 0.21f) {
            var box = entity.getBoundingBox();
            double x = Mth.lerp(random.nextDouble(), box.minX, box.maxX);
            double z = Mth.lerp(random.nextDouble(), box.minZ, box.maxZ);
            drops.rainOn(world, new Vec3(x, box.maxY, z));
        }
        return feed > 0 || source.activity >= 0.25f || source.submersion > 0.0f || attached;
    }

    private static Vec3 worldPosition(Entity entity, RainOutlet outlet) {
        if (outlet.socket() != null) {
            var pose = VfxBoneSocketRegistry.sample(entity, outlet.socket(), 1.0f);
            if (pose != null) {
                // A render provider may sample between ticks. Move its local displacement to
                // this physics tick before interpolating the bead with the rest of the model.
                Vec3 actor = pose.actorPosition();
                return actor == null ? pose.worldPosition()
                        : pose.worldPosition().add(entity.position().subtract(actor));
            }
        }
        var box = entity.getBoundingBox();
        float rotation = (entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot()) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(rotation);
        float cos = Mth.cos(rotation);
        double localX = outlet.x() * box.getXsize();
        double localZ = outlet.z() * box.getZsize();
        return new Vec3((box.minX + box.maxX) * 0.5 + cos * localX - sin * localZ,
                box.minY + outlet.y() * box.getYsize(),
                (box.minZ + box.maxZ) * 0.5 + sin * localX + cos * localZ);
    }

    int instanceCapacity(ClientLevel world) {
        return world == level ? drops.capacity() : 0;
    }

    public void clear() {
        level = null;
        sources.clear();
        drops.clear();
        tick = 0;
        resetTargets();
    }

    private static final class Source {
        final Entity entity;
        List<RainOutlet> origins;
        RainDropFlight.Bead[] outlets;
        EntitySurfaceProfile profile;
        EntitySurfaceProfile selected;
        long seenTick;
        boolean authored;
        RainBodyFlow flow;
        Vec3[] positions;
        float activity;
        float feed;
        float submersion;

        Source(Entity entity, EntitySurfaceProfile profile) {
            this.entity = entity;
            this.profile = this.selected = profile;
            setup(profile);
        }

        void setup(EntitySurfaceProfile next) {
            origins = next.runoffOutlets();
            if (origins.isEmpty()) origins = entity.getBbHeight() > entity.getBbWidth() * 1.4f ? UPRIGHT : WIDE;
            long seed = entity.getUUID().getLeastSignificantBits();
            float size = Mth.clamp(entity.getBbHeight() / 1.8f, 0.65f, 1.45f);
            flow = new RainBodyFlow(origins.size());
            positions = new Vec3[origins.size()];
            outlets = new RainDropFlight.Bead[origins.size()];
            for (int i = 0; i < origins.size(); i++) {
                float variation = ((seed >>> (i * 13)) & 255) / 255.0f;
                outlets[i] = new RainDropFlight.Bead(size * (0.0060f + 0.0034f * variation), 0.78f + 0.51f * variation);
            }
        }
    }
}
