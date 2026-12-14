package com.kltyton.luoyu.api;

import com.kltyton.luoyu.client.RainClient;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.world.phys.Vec3;

/**
 * Public client-side API for mods that emit custom falling droplets or submit rain-catching
 * canopies (such as umbrellas) into Luoyu's rain simulation.
 */
public final class LuoyuWaterApi {
    @FunctionalInterface
    public interface CanopySource {
        /** Submit active canopies for the current client tick via {@code sink}. */
        void collectCanopies(Consumer<WaterCanopy> sink);
    }

    public static void registerCanopySource(CanopySource source) {
        RainClient.INSTANCE.registerCanopySource(Objects.requireNonNull(source, "source"));
    }

    public static void unregisterCanopySource(CanopySource source) {
        RainClient.INSTANCE.unregisterCanopySource(source);
    }

    /**
     * Emits a single falling droplet into the active block rain simulation on the client thread.
     *
     * @param origin   world-space origin in blocks
     * @param velocity initial velocity in blocks/second (must be finite, non-upward, speed <= 32)
     * @param radius   droplet radius in blocks ({@code 0.0005 .. 0.018})
     * @return {@code true} if the droplet was accepted into the active simulation
     */
    public static boolean emitDrop(Vec3 origin, Vec3 velocity, float radius) {
        return RainClient.INSTANCE.emitDrop(origin, velocity, radius);
    }
}
