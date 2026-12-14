package com.kltyton.luoyu.client.rain;

import java.nio.ByteBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** One compact instance per physical event. All time-dependent presentation runs on the GPU. */
record RainDropBatch(ByteBuffer data, BlockPos origin) {
    void segment(Vec3 a, Vec3 b, float radius, float amount, int kind, float phase, float limit) {
        put(a, radius, amount, kind, phase, limit, b.x - a.x, b.y - a.y, b.z - a.z);
    }

    void put(Vec3 start, float a, float b, int kind, float phase, float limit, double x, double y, double z) {
        data.putFloat((float) (start.x - origin.getX())).putFloat((float) (start.y - origin.getY()))
                .putFloat((float) (start.z - origin.getZ())).putFloat(a).putFloat(b);
        data.putFloat(kind).putFloat(phase).putFloat(limit);
        data.putFloat((float) x).putFloat((float) y).putFloat((float) z);
    }
}
