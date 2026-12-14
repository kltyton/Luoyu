package com.kltyton.luoyu.client.wetness;

/**
 * Pure-Java authoritative environmental wetness, rain-coalescing, and thermal/biome drying math.
 *
 * <p>Shared directly by {@code EntityWetnessTracker} (zero duplicated logic) so client ticks and
 * headless unit tests exercise the exact same physical equations.</p>
 */
public final class EntityWetnessPhysics {
    public static final float DT_SECONDS = 0.05f;
    public static final float WATER_SOAK_RATE = 2.6f;          // full soak in ~0.4s when submerged
    public static final float RAIN_WET_SOAK_RATE = 0.052f;     // ~19-26s to fully soak cloth in rain
    public static final float RAIN_DROP_BUILD_RATE = 0.068f;   // starts sparse, coalesces over ~15-20s
    public static final float BASE_WET_DRY_RATE = 0.011f;      // ~90s slow natural drying in temperate shade
    public static final float BASE_DROP_DRY_RATE = 0.017f;     // ~58s gradual droplet evaporation after rain
    public static final float RAIN_EXPOSURE_RISE = 0.70f;
    public static final float RAIN_EXPOSURE_FALL = 0.24f;      // optical film relaxes even after the supply stops

    public static final class MoistureState {
        public float wetness;
        public float rainExposure;
        /** Whole-body moisture left by rain, independent of a local wading band. */
        public float rainWetness;
        public float dropletAccumulation;
        public float submersion;
        /** Normalized vertical body height soaked via wading & capillary wicking (0 = none, 0.35 = knees, 1.0 = head). */
        public float soakedHeight;

        // A coating can stay visibly wet long after the last drop arrived.
        // Only a new dose can advance the sequence of incoming packets.
        private double runoffTime;
        private float lastAdvance;
        private float incomingRain;

        public float runoffSeconds(float partialTick) {
            return (float) (runoffTime - lastAdvance * (1.0f - clamp01(partialTick)));
        }

        public float incomingRain() {
            return incomingRain;
        }

        private void advanceRunoff(float dt, float rain, float immersion) {
            incomingRain = rain;
            lastAdvance = Math.max(rain, immersion * 0.58f) * dt;
            runoffTime += lastAdvance;
            if (wetness == 0.0f && dropletAccumulation == 0.0f && runoffTime >= 3600.0) {
                runoffTime %= 3600.0;
            }
        }

        public float dropletActivity() {
            return computeDropletActivity(wetness, rainExposure, dropletAccumulation, submersion);
        }
    }

    /** Computes continuous storm intensity in {@code [0,1]} from vanilla rain & thunder levels. */
    public static float stormIntensity(float rainLevel, float thunderLevel) {
        return clamp01(clamp01(rainLevel) * (0.72f + 0.28f * clamp01(thunderLevel)));
    }

    /**
     * Advances a {@link MoistureState} by one tick ({@code dtSeconds}).
     *
     * @param state          mutable moisture state
     * @param inWater        whether entity is currently submerged or in water
     * @param inRain         whether entity is exposed to active rainfall
     * @param stormIntensity normalized rain/thunder intensity {@code [0,1]}
     * @param dryingFactor   local evaporation speed multiplier (see {@link #dryingMultiplier})
     * @param dtSeconds      elapsed step duration in seconds (normally {@value #DT_SECONDS})
     */
    public static void step(
            MoistureState state,
            boolean inWater,
            boolean inRain,
            float stormIntensity,
            float dryingFactor,
            float dtSeconds) {
        step(state, inWater ? 1.0f : 0.0f, inRain, stormIntensity, dryingFactor, dtSeconds);
    }

    /**
     * Advances a {@link MoistureState} by one tick ({@code dtSeconds}) with continuous wading depth.
     *
     * @param state          mutable moisture state
     * @param wadingRatio    normalized water height on body ({@code 0.0} dry, {@code 0.35} knees, {@code 1.0} submerged)
     * @param inRain         whether entity is exposed to active rainfall
     * @param stormIntensity normalized rain/thunder intensity {@code [0,1]}
     * @param dryingFactor   local evaporation speed multiplier (see {@link #dryingMultiplier})
     * @param dtSeconds      elapsed step duration in seconds (normally {@value #DT_SECONDS})
     */
    public static void step(
            MoistureState state,
            float wadingRatio,
            boolean inRain,
            float stormIntensity,
            float dryingFactor,
            float dtSeconds) {
        float dt = Math.max(0.0f, dtSeconds);
        float intensity = clamp01(stormIntensity);
        float wade = clamp01(wadingRatio);
        boolean inWater = wade > 0.01f;
        inRain = inRain && intensity > 0.0f;
        state.advanceRunoff(dt, inRain && wade < 0.88f ? intensity : 0.0f, inWater ? wade : 0.0f);

        float dryRate = BASE_WET_DRY_RATE * Math.max(0.45f, dryingFactor);
        if (inRain) {
            float target = clamp01(0.32f + 0.68f * intensity);
            state.rainWetness = approach(state.rainWetness, Math.max(target, state.rainWetness),
                    RAIN_WET_SOAK_RATE * (0.28f + 0.92f * intensity) * dt);
        } else {
            state.rainWetness = approach(state.rainWetness, 0.0f, dryRate * dt);
        }

        if (wade >= 0.88f) {
            // Fully submerged in water: entire body saturates quickly; air droplets wait until emergence
            state.submersion = approach(state.submersion, 1.0f, 6.0f * dt);
            state.soakedHeight = approach(state.soakedHeight, 1.0f, 3.2f * dt);
            state.wetness = approach(state.wetness, 1.0f, WATER_SOAK_RATE * dt);
            state.dropletAccumulation = approach(state.dropletAccumulation, 0.92f, 2.2f * dt);
            state.rainExposure = approach(state.rainExposure, 0.0f, 3.0f * dt);
            return;
        }

        if (inWater) {
            // Partial wading (ankles / knees / waist in water):
            // Physically soak up to waterline + 14% capillary upward wicking while keeping upper body responsive to rain/dry air!
            state.submersion = approach(state.submersion, wade, 6.0f * dt);
            float capillaryTarget = clamp01(wade + 0.14f);
            if (state.soakedHeight < capillaryTarget) {
                state.soakedHeight = approach(state.soakedHeight, capillaryTarget, 1.6f * dt);
            } else {
                float mult = Math.max(0.45f, dryingFactor);
                state.soakedHeight = approach(state.soakedHeight, capillaryTarget, BASE_WET_DRY_RATE * 0.85f * mult * dt);
            }
            float wadeWetFloor = clamp01(0.42f + wade * 0.65f);
            if (state.wetness < wadeWetFloor) {
                state.wetness = approach(state.wetness, wadeWetFloor, WATER_SOAK_RATE * 0.75f * dt);
            }
            // Wading splashes/wicking also leave real surface droplets right above the waterline
            float wadeDropFloor = clamp01(0.28f + wade * 0.55f);
            if (state.dropletAccumulation < wadeDropFloor) {
                state.dropletAccumulation = approach(state.dropletAccumulation, wadeDropFloor, 0.85f * dt);
            }
        } else {
            state.submersion = approach(state.submersion, 0.0f, 5.0f * dt);
        }

        if (inRain) {
            state.rainExposure = approach(state.rainExposure, intensity, RAIN_EXPOSURE_RISE * dt);
            float targetWetness = clamp01(0.32f + 0.68f * intensity);
            float wetRate = RAIN_WET_SOAK_RATE * (0.28f + 0.92f * intensity);
            state.wetness = approach(state.wetness, Math.max(state.wetness, targetWetness), wetRate * dt);

            float targetDrops = clamp01(intensity * 1.04f);
            float dropRate = RAIN_DROP_BUILD_RATE * (0.25f + 0.95f * intensity);
            float accumulationRate = targetDrops >= state.dropletAccumulation ? dropRate : BASE_DROP_DRY_RATE * 0.75f;
            state.dropletAccumulation = approach(state.dropletAccumulation, targetDrops, accumulationRate * dt);
        } else {
            state.rainExposure = approach(state.rainExposure, 0.0f, RAIN_EXPOSURE_FALL * dt);
            if (!inWater && (state.wetness > 0.0f || state.dropletAccumulation > 0.0f || state.soakedHeight > 0.0f)) {
                float mult = Math.max(0.45f, dryingFactor);
                state.dropletAccumulation = approach(state.dropletAccumulation, 0.0f, BASE_DROP_DRY_RATE * mult * dt);
                state.wetness = approach(state.wetness, 0.0f, BASE_WET_DRY_RATE * mult * dt);
                // Lingering wading tide-mark recedes slowly as moisture evaporates
                if (state.soakedHeight > 0.0f) {
                    state.soakedHeight = approach(state.soakedHeight, 0.0f, BASE_WET_DRY_RATE * 0.78f * mult * dt);
                    state.wetness = Math.max(state.rainWetness, Math.min(state.wetness, state.soakedHeight * 5.0f));
                    state.dropletAccumulation = Math.min(state.dropletAccumulation, Math.max(state.wetness, state.rainWetness));
                }
            }
        }
    }

    /**
     * Pure environmental drying speed multiplier calculation combining fire, dimension, biome
     * temperature/aridity, clear direct sunlight, artificial block light, and nearby heat blocks.
     */
    public static float dryingMultiplier(
            boolean onFire,
            boolean isNether,
            float biomeTemp,
            boolean biomeArid,
            boolean clearDirectSun,
            int blockLight,
            float heatBlockBonus) {
        if (onFire) {
            return 8.0f;
        }
        if (isNether) {
            return 5.5f;
        }
        float biomeFactor = 1.0f;
        if (biomeArid && biomeTemp >= 1.5f) {
            biomeFactor = 3.0f; // Desert / Badlands
        } else if (biomeArid && biomeTemp >= 0.9f) {
            biomeFactor = 2.15f; // Savanna / Arid warm
        } else if (biomeTemp >= 1.2f) {
            biomeFactor = 1.55f;
        } else if (biomeTemp < 0.2f) {
            biomeFactor = 0.72f; // Cold / Snowy
        }

        float sunFactor = clearDirectSun ? 1.35f : 0.88f;
        float lightBonus = blockLight >= 7 ? (blockLight - 6) * 0.14f : 0.0f;
        return Math.max(0.45f, biomeFactor * sunFactor + lightBonus + Math.max(0.0f, heatBlockBonus));
    }

    /** Net volume per second at a rim. Stored upstream water is accounted for by the bead. */
    public static float runoffRate(float activity, float rainExposure, float collection) {
        float retained = clamp01((activity - 0.23f) / 0.77f);
        float feed = clamp01(rainExposure);
        float incoming = retained * feed * (1.10f + 0.19f * retained) * collection;
        float drainage = (1.0f - feed) * (0.16f + 0.18f * (1.0f - retained));
        return incoming - drainage;
    }

    public static float computeDropletActivity(
            float wetness, float rainExposure, float dropletAccum, float submersion) {
        if (wetness <= 0.0f && dropletAccum <= 0.0f) {
            return 0.0f;
        }
        float dryAirFactor = clamp01(1.0f - submersion) * clamp01((0.90f - submersion) * 10.0f);
        float combined = Math.max(dropletAccum, Math.min(wetness * 0.45f, rainExposure));
        return clamp01(combined * dryAirFactor);
    }

    public static float approach(float current, float target, float delta) {
        if (current < target) {
            return Math.min(target, current + delta);
        }
        return Math.max(target, current - delta);
    }

    public static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0.0f, Math.min(1.0f, value)) : 0.0f;
    }
}
