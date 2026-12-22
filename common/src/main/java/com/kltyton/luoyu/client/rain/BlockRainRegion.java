package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.host.LumenMcCompat;
import com.kltyton.luoyu.client.config.RainSettings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bounded selection of open rain columns. Sampling an exposed face does not wet it.
 * A gust can miss, strike another shape, hit an entity or land in water instead.
 */
public final class BlockRainRegion {
    public static final BlockRainRegion INSTANCE = new BlockRainRegion();
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final int HEIGHT = 7;
    private static final int PROBES_PER_TICK = 320;
    private static final int MAX_TARGETS = 1024;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
    private final List<Target> collected = new ArrayList<>();
    private List<Target> nearby = List.of();
    private List<Target> windows = List.of();
    private List<Target> overhangs = List.of();
    private List<BlockPos> offsets = List.of();
    private @Nullable ClientLevel level;
    private @Nullable BlockPos scanCenter;
    final RainAirColumns air = new RainAirColumns();
    private int scanIndex;
    private int radius;
    final RainDropFlight drops = new RainDropFlight();

    /** On-demand readout for inspecting a pane from either side, on the client thread. */
    public int countGlassContacts(AABB area, Direction face) {
        return RainContactFilm.INSTANCE.countGlass(area, face);
    }

    public int radius(ClientLevel world) {
        return level == world ? radius : 0;
    }

    public boolean emitDrop(Vec3 origin, Vec3 velocity, float radius) {
        return drops.emit(origin, velocity, radius);
    }

    public void clear() {
        drops.clear();
        air.clear();
        nearby = windows = overhangs = List.of();
        level = null;
        scanCenter = null;
        collected.clear();
    }

    public void tick(ClientLevel world, float intensity, int scanRadius, float rate, int splashCount, RainSettings options) {
        if (scanRadius == 0 || !options.blocks() || !world.dimensionType().hasSkyLight()) {
            if (level != null) clear();
            return;
        }
        if (world != level) {
            clear();
            level = world;
        }
        var camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) return;
        Vec3 eye = LumenMcCompat.mainCameraPosition();
        drops.beginTick(world, camera, splashCount, options.splashes(), options.waterRipples(), eye);
        if (options.nearbyRain()) {
            air.update(world, eye, scanRadius, intensity, rate);
        } else {
            air.clear();
        }
        if (radius != scanRadius) {
            radius = scanRadius;
            offsets = orderedOffsets();
            scanCenter = null;
            nearby = List.of();
        }
        if (intensity <= 0.0f || rate <= 0.0f) return;
        boolean needBlocks = options.eaveDrips() || options.glassBeads() || options.splashes() || options.waterRipples();
        if (needBlocks) {
            BlockPos focus = BlockPos.containing(eye.x, eye.y, eye.z);
            if (scanCenter == null || scanCenter.distSqr(focus) > 12.0 || scanIndex >= offsets.size()) {
                if (scanCenter == null || scanCenter.distSqr(focus) > 36.0) nearby = List.of();
                scanCenter = focus;
                scanIndex = 0;
                collected.clear();
            }
            int end = Math.min(offsets.size(), scanIndex + PROBES_PER_TICK);
            while (scanIndex < end && collected.size() < MAX_TARGETS) {
                cursor.setWithOffset(scanCenter, offsets.get(scanIndex++));
                collect(world, cursor);
            }
            if (collected.size() >= MAX_TARGETS) scanIndex = offsets.size();
            if (scanIndex == offsets.size() || nearby.isEmpty()) {
                nearby = List.copyOf(collected);
                windows = options.glassBeads() ? nearby.stream().filter(Target::window).limit(32).toList() : List.of();
                overhangs = options.eaveDrips() ? nearby.stream().filter(Target::overhang).limit(24).toList() : List.of();
            }
        } else {
            nearby = windows = overhangs = List.of();
            collected.clear();
            scanCenter = null;
        }
        drops.rain(world, eye, intensity, rate, nearby, overhangs, windows, radius,
                options.canopies(), options.eaveDrips(), options.glassBeads(), options.nearbyRain(),
                options.splashes() || options.waterRipples());
    }

    private void collect(ClientLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.BARRIER)) return;
        var shape = state.getCollisionShape(world, pos);
        if (shape.isEmpty()) return;
        var box = shape.bounds();
        int mask = 0;
        for (Direction side : SIDES) {
            sample.setWithOffset(pos, side);
            if (world.getBlockState(sample).isAir() && world.isRainingAt(sample)) mask |= 1 << side.get3DDataValue();
        }
        sample.setWithOffset(pos, Direction.UP);
        boolean top = world.canSeeSky(sample);
        if (top || mask != 0) {
            sample.setWithOffset(pos, Direction.DOWN);
            boolean overhang = top && mask != 0 && world.getBlockState(sample).isAir();
            boolean window = mask != 0 && RainSupport.isGlass(state);
            collected.add(new Target(box.move(pos), top, mask, overhang && !window, window));
        }
    }

    /** Bias some incoming paths towards exposed edges and windward walls. Never prescribe the hit. */
    record Target(AABB box, boolean top, int sides, boolean overhang, boolean window) {
        Vec3 aim(ThreadLocalRandom rng, double wx, double wz) {
            double x = box.minX + rng.nextDouble() * box.getXsize();
            double z = box.minZ + rng.nextDouble() * box.getZsize();
            if (sides == 0) return new Vec3(x, box.maxY, z);
            int choice = rng.nextInt(Integer.bitCount(sides));
            for (Direction side : SIDES) {
                if ((sides & 1 << side.get3DDataValue()) == 0 || choice-- != 0) continue;
                double normalWind = side.getStepX() * wx + side.getStepZ() * wz;
                boolean wall = window || normalWind < -0.04 && (!top || rng.nextFloat() < (overhang ? 0.26f : 0.62f));
                // A flush face must be crossed, not merely grazed at the very end of the ray.
                double edge = wall ? 0.001 : 0.004 + 0.036 * rng.nextDouble();
                if (side.getStepX() != 0) x = side == Direction.WEST ? box.minX + edge : box.maxX - edge;
                if (side.getStepZ() != 0) z = side == Direction.NORTH ? box.minZ + edge : box.maxZ - edge;
                double y = wall ? box.minY + rng.nextDouble() * box.getYsize() : box.maxY;
                return new Vec3(x, y, z);
            }
            return new Vec3(x, box.maxY, z);
        }
    }

    private List<BlockPos> orderedOffsets() {
        List<BlockPos> positions = new ArrayList<>();
        for (int z = -radius; z <= radius; z++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + z * z > radius * radius) continue;
                for (int y = -HEIGHT; y <= HEIGHT; y++) positions.add(new BlockPos(x, y, z));
            }
        }
        positions.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
        return List.copyOf(positions);
    }
}
