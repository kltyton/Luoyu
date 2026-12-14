package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.client.scene.world.MinecraftWorldGeometryCache;
import com.kltyton.lumenfx.client.scene.world.MinecraftWorldGeometryCache.FluidKind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jspecify.annotations.Nullable;

/** The actual constituent box of a hit. A stair's outer bounds do not describe its tread. */
record RainSupport(BlockPos pos, BlockState state, AABB box, float response, boolean transparent) {
    static final double EPS = 0.00015;
    private static final AABB UNIT = new AABB(0, 0, 0, 1, 1, 1);

    static @Nullable RainSupport at(ClientLevel level, BlockPos pos, Vec3 point, Direction side) {
        BlockState state = level.getBlockState(pos);
        var shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) return null;
        double x = point.x - pos.getX() - EPS * side.getStepX();
        double y = point.y - pos.getY() - EPS * side.getStepY();
        double z = point.z - pos.getZ() - EPS * side.getStepZ();
        AABB found = null;
        if (shape == Shapes.block()) {
            if (UNIT.contains(x, y, z)) found = UNIT;
        } else {
            for (var part : shape.toAabbs()) {
                if (part.contains(x, y, z)) {
                    found = part;
                    break;
                }
            }
        }
        if (found == null) return null;
        var material = MinecraftWorldGeometryCache.classifySurfaceMaterial(state, FluidKind.NONE);
        boolean transparent = isGlass(state, material);
        float response = transparent ? 1.09f : switch (material) {
            case DIRT_SAND -> 0.42f;
            case WOOD -> 0.86f;
            case FOLIAGE, GLASS, METAL -> 1.09f;
            case ICE_SNOW -> 0.28f;
            default -> 1.0f;
        };
        return new RainSupport(pos.immutable(), state, found.move(pos), response, transparent);
    }

    static @Nullable RainSupport beyond(ClientLevel level, Vec3 point, Direction side) {
        BlockPos block = BlockPos.containing(point.x - EPS * side.getStepX(),
                point.y - EPS * side.getStepY(), point.z - EPS * side.getStepZ());
        return at(level, block, point, side);
    }

    /** Exposed adjacent cells distinguish the two sides of a pane within a single block. */
    boolean facesRain(ClientLevel level, Direction face) {
        return level.isRainingAt(pos.relative(face));
    }

    boolean matches(ClientLevel level) {
        return level.getBlockState(pos) == state;
    }

    double plane(Direction face) {
        return switch (face) {
            case NORTH -> box.minZ;
            case SOUTH -> box.maxZ;
            case WEST -> box.minX;
            case EAST -> box.maxX;
            case UP -> box.maxY;
            default -> box.minY;
        };
    }

    static double coord(Vec3 p, Direction face) {
        return face.getStepX() != 0 ? p.x : face.getStepZ() != 0 ? p.z : p.y;
    }

    double channel(Direction face, double lateral) {
        boolean alongX = face.getStepX() == 0;
        double start = alongX ? box.minX : box.minZ;
        double length = alongX ? box.getXsize() : box.getZsize();
        // Jittered nearest valley in world space. A run of stacked wall blocks shares the
        // same relief. A narrow pane or stair constituent never pulls across an opening.
        double pitch = transparent ? 0.106 : 0.233;
        int seed = (int) Math.floor(plane(face) * 16) * 73428767 ^ face.get3DDataValue() * 15731;
        int cell = (int) Math.floor(lateral / pitch);
        double best = lateral, distance = 0.19;
        for (int n = cell - 1; n <= cell + 1; n++) {
            int hash = seed ^ n * 0x9e3779b9;
            hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
            hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
            double candidate = (n + 0.13 + 0.74 * ((hash >>> 8) & 65535) / 65535.0) * pitch;
            if (candidate > start && candidate < start + length && Math.abs(candidate - lateral) < distance) {
                distance = Math.abs(candidate - lateral);
                best = candidate;
            }
        }
        return best;
    }

    static boolean isGlass(BlockState state) {
        return isGlass(state, MinecraftWorldGeometryCache.classifySurfaceMaterial(state, FluidKind.NONE));
    }

    private static boolean isGlass(BlockState state, MinecraftWorldGeometryCache.SurfaceMaterial material) {
        return material == MinecraftWorldGeometryCache.SurfaceMaterial.GLASS
                || state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassPaneBlock;
    }

    float opticalResponse(Direction face) {
        if (!transparent) return response;
        // Negative values carry the depth of the exact piece struck, including thin panes.
        return (float) -Math.abs(plane(face) - plane(face.getOpposite()));
    }

    Direction rim(Vec3 p) {
        Direction x = p.x - box.minX < box.maxX - p.x ? Direction.WEST : Direction.EAST;
        Direction z = p.z - box.minZ < box.maxZ - p.z ? Direction.NORTH : Direction.SOUTH;
        return Math.abs(p.x - plane(x)) < Math.abs(p.z - plane(z)) ? x : z;
    }

    /** Water on a wall can continue down the next block or land on a ledge. */
    static Vec3 offset(Vec3 p, Direction d, double amount) {
        return p.add(d.getStepX() * amount, d.getStepY() * amount, d.getStepZ() * amount);
    }
}
