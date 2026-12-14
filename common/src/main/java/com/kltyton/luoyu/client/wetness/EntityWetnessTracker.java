package com.kltyton.luoyu.client.wetness;

import com.kltyton.lumenfx.api.client.surface.EntitySurfaceOverlays;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceState;
import com.kltyton.luoyu.client.rain.MovingCanopies;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/**
 * Client-side environmental moisture & drying tracker owned by Luoyu.
 *
 * <p>Simulates rain accumulation, wading/submersion soaking, sheltered canopy protection, and
 * thermal/biome evaporation, supplying base surface moisture into LumenFX's entity PBR pipeline.</p>
 */
public final class EntityWetnessTracker {
    private static final int STALE_TICK_LIMIT = 40;
    private static final Int2ObjectOpenHashMap<TrackedEntity> TRACKED = new Int2ObjectOpenHashMap<>();
    private static long tickCounter = 0L;

    public static void clear() {
        TRACKED.clear();
    }

    public static void tick(Minecraft minecraft, float stormIntensity, boolean simulateFlight) {
        ClientLevel level = minecraft.level;
        if (level == null) {
            if (!TRACKED.isEmpty()) TRACKED.clear();
            return;
        }
        if (!EntitySurfaceOverlays.hasAnyProfiles() && !EntitySurfaceOverlays.hasStateProviders()) {
            return;
        }
        tickCounter++;
        long currentTick = tickCounter;
        Entity camEntity = minecraft.getCameraEntity() != null ? minecraft.getCameraEntity() : minecraft.player;
        double camX = camEntity != null ? camEntity.getX() : 0.0;
        double camY = camEntity != null ? camEntity.getY() : 0.0;
        double camZ = camEntity != null ? camEntity.getZ() : 0.0;
        boolean hasCam = camEntity != null;
        boolean hasProviders = EntitySurfaceOverlays.hasStateProviders();

        for (Entity entity : level.entitiesForRendering()) {
            if (entity == null || entity.isRemoved()) continue;
            boolean isPlayer = entity instanceof Player;
            if (!isPlayer && hasCam) {
                double dx = entity.getX() - camX;
                double dy = entity.getY() - camY;
                double dz = entity.getZ() - camZ;
                if (dx * dx + dy * dy + dz * dz > 64.0 * 64.0) continue;
            }
            Identifier typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            if (!hasProviders && !EntitySurfaceOverlays.mayMatchEntityType(typeId, isPlayer, entity.getUUID())) {
                continue;
            }
            TrackedEntity entry = TRACKED.get(entity.getId());
            if (entry == null || !entry.uuid.equals(entity.getUUID())) {
                entry = new TrackedEntity(entity.getUUID());
                TRACKED.put(entity.getId(), entry);
            }
            entry.lastSeenTick = currentTick;
            entry.contactDriven = simulateFlight;
            updateEnvironment(level, entity, entry, stormIntensity);
        }

        IntIterator it = TRACKED.keySet().iterator();
        while (it.hasNext()) {
            int id = it.nextInt();
            TrackedEntity entry = TRACKED.get(id);
            if (entry == null || (currentTick - entry.lastSeenTick) > STALE_TICK_LIMIT) {
                it.remove();
            }
        }
    }

    public static @Nullable EntitySurfaceState sampleBase(Entity entity, float partialTick, double distanceToCameraSq) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        if (entry == null || !entry.uuid.equals(entity.getUUID())) return null;
        float wetness = entry.moisture.wetness;
        float rainExposure = entry.moisture.rainExposure;
        float submersion = entry.moisture.submersion;
        float dropletActivity = EntityWetnessPhysics.computeDropletActivity(
                wetness, rainExposure, entry.moisture.dropletAccumulation, submersion);
        float timeSeconds = entry.waterTime(false, rainExposure, partialTick);
        return new EntitySurfaceState(
                wetness,
                rainExposure,
                submersion,
                dropletActivity,
                0.0f,
                0.0f,
                timeSeconds,
                entry.seed,
                distanceToCameraSq,
                entry.moisture.soakedHeight,
                entry.moisture.rainWetness);
    }

    public static EntitySurfaceState finalizeState(Entity entity, float partialTick,
                                                   EntitySurfaceState state, boolean authoredExposure) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        if (entry == null || !entry.uuid.equals(entity.getUUID())) return state;
        entry.customRain = authoredExposure;
        if (!authoredExposure) return state;
        float timeSeconds = entry.waterTime(true, state.rainExposure(), partialTick);
        return new EntitySurfaceState(
                state.wetness(),
                state.rainExposure(),
                state.submersion(),
                state.dropletActivity(),
                state.sheenBoost(),
                state.frostLevel(),
                timeSeconds,
                state.entitySeed(),
                state.distanceToCameraSq(),
                state.soakedHeight(),
                state.rainWetness());
    }

    public static boolean authoredRain(Entity entity) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        return entry != null && entry.uuid.equals(entity.getUUID()) && entry.customRain;
    }

    /** Exposure schedules candidate flights but by itself cannot add a film. */
    public static float skyExposure(Entity entity) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        return entry != null && entry.uuid.equals(entity.getUUID()) ? entry.exposure : 0;
    }

    public static void collectContact(Entity entity, float radius) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        if (entry == null || !entry.uuid.equals(entity.getUUID()) || !entry.contactDriven) return;
        float r = radius / 0.005f;
        entry.captured = Math.min(24.0f, entry.captured + 5.0f * r * r * r);
    }

    /** The visible coating relaxes in shelter. Do not feed that same water back into a tip each tick. */
    public static float incidentRain(Entity entity, float reported) {
        TrackedEntity entry = TRACKED.get(entity.getId());
        if (entry == null || !entry.uuid.equals(entity.getUUID()) || entry.customRain) return reported;
        return Math.min(entry.moisture.incomingRain(), entry.moisture.rainExposure);
    }

    private static void updateEnvironment(ClientLevel level, Entity entity, TrackedEntity entry,
                                          float stormIntensity) {
        float wadingRatio = 0.0f;
        if (entity.isUnderWater()) {
            wadingRatio = 1.0f;
        } else if (entity.isInWater()) {
            double fluidH = entity.getFluidHeight(FluidTags.WATER);
            float bbH = Math.max(entity.getBbHeight(), 0.25f);
            wadingRatio = EntityWetnessPhysics.clamp01(fluidH > 0.01 ? (float) (fluidH / bbH) : 0.35f);
        } else {
            BlockPos feetPosCheck = entity.blockPosition();
            var fluid = level.getFluidState(feetPosCheck);
            if (fluid.is(FluidTags.WATER)) {
                double surfaceY = feetPosCheck.getY() + fluid.getHeight(level, feetPosCheck);
                float fluidFrac = (float) Math.max(0.0, surfaceY - entity.getY());
                float bbH = Math.max(entity.getBbHeight(), 0.25f);
                wadingRatio = EntityWetnessPhysics.clamp01(fluidFrac / bbH);
            }
        }
        boolean inRain = false;
        BlockPos feetPos = entity.blockPosition();
        BlockPos eyePos = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
        if (wadingRatio < 0.88f && stormIntensity > 0.014f) {
            inRain = (level.isRainingAt(feetPos) || level.isRainingAt(eyePos))
                    && !MovingCanopies.sheltered(entity.getX(), entity.getEyeY(), entity.getZ());
        }

        entry.exposure = inRain ? stormIntensity : 0;
        if (entry.contactDriven) {
            stormIntensity = Math.min(1, entry.captured);
            entry.captured -= stormIntensity;
            inRain = stormIntensity > 0 && wadingRatio < 0.88f;
        } else {
            entry.captured = 0;
        }

        if (wadingRatio < 0.88f && !inRain
                && (entry.moisture.wetness > 0.0f || entry.moisture.dropletAccumulation > 0.0f || entry.moisture.soakedHeight > 0.0f)) {
            if (entry.cachedDryingFactor <= 0.0f || ((tickCounter + entity.getId()) % 20L) == 0L) {
                entry.cachedDryingFactor = computeEnvironmentalDryingFactor(level, entity, feetPos, eyePos);
            }
        }
        EntityWetnessPhysics.step(
                entry.moisture, wadingRatio, inRain, stormIntensity, entry.cachedDryingFactor, EntityWetnessPhysics.DT_SECONDS);
    }

    private static float computeEnvironmentalDryingFactor(
            ClientLevel level, Entity entity, BlockPos feetPos, BlockPos eyePos) {
        float biomeTemp = 0.8f;
        boolean biomeArid = false;
        try {
            Holder<Biome> biomeHolder = level.getBiome(feetPos);
            Biome biome = biomeHolder.value();
            biomeTemp = biome.getBaseTemperature();
            biomeArid = !biome.hasPrecipitation();
        } catch (Throwable ignored) {
        }

        boolean clearDirectSun = !level.isRaining() && level.isBrightOutside() && level.canSeeSky(eyePos);
        int blockLight = Math.max(
                level.getBrightness(LightLayer.BLOCK, feetPos),
                level.getBrightness(LightLayer.BLOCK, eyePos));

        float heatBlockBonus = 0.0f;
        if (blockLight >= 1 || level.getBlockState(feetPos.below()).is(Blocks.MAGMA_BLOCK)) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int cx = feetPos.getX();
            int cy = feetPos.getY();
            int cz = feetPos.getZ();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        int distSq = dx * dx + dy * dy + dz * dz;
                        if (distSq > 11) continue;
                        cursor.set(cx + dx, cy + dy, cz + dz);
                        BlockState state = level.getBlockState(cursor);
                        if (state.isAir()) continue;
                        float strength = heatSourceStrength(state);
                        if (strength > 0.0f) {
                            float falloff = 1.0f / (1.0f + distSq * 0.22f);
                            heatBlockBonus = Math.max(heatBlockBonus, strength * falloff);
                        }
                    }
                }
            }
        }

        return EntityWetnessPhysics.dryingMultiplier(
                entity.isOnFire(),
                level.dimension() == Level.NETHER,
                biomeTemp,
                biomeArid,
                clearDirectSun,
                blockLight,
                heatBlockBonus);
    }

    private static float heatSourceStrength(BlockState state) {
        if (state.getFluidState().is(FluidTags.LAVA)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)) {
            return 4.5f;
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            return state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT) ? 0.0f : 4.2f;
        }
        if (state.is(Blocks.MAGMA_BLOCK)) {
            return 2.6f;
        }
        if (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER)) {
            return state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) ? 2.4f : 0.0f;
        }
        if (state.is(Blocks.TORCH)
                || state.is(Blocks.WALL_TORCH)
                || state.is(Blocks.SOUL_TORCH)
                || state.is(Blocks.SOUL_WALL_TORCH)
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.SOUL_LANTERN)
                || state.is(Blocks.JACK_O_LANTERN)
                || state.is(Blocks.GLOWSTONE)
                || state.is(Blocks.SHROOMLIGHT)) {
            return 1.5f;
        }
        return 0.0f;
    }

    private static float hashSeed(UUID uuid) {
        long bits = uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits();
        int mixed = (int) (bits ^ (bits >>> 32));
        return ((mixed & 0xFFFF) / 65535.0f) * 37.0f;
    }

    private static final class TrackedEntity {
        final UUID uuid;
        final float seed;
        final EntityWetnessPhysics.MoistureState moisture = new EntityWetnessPhysics.MoistureState();
        float cachedDryingFactor = 1.0f;
        long lastSeenTick;
        boolean customRain;
        boolean contactDriven;
        float exposure;
        float captured;
        private long authoredTick = Long.MIN_VALUE;
        private double suppliedTime;
        private float suppliedAdvance;

        float waterTime(boolean authored, float rain, float partial) {
            if (!authored) return moisture.runoffSeconds(partial);
            if (authoredTick != tickCounter) {
                if (authoredTick == Long.MIN_VALUE) suppliedTime = moisture.runoffSeconds(0);
                authoredTick = tickCounter;
                suppliedAdvance = EntityWetnessPhysics.clamp01(rain) * EntityWetnessPhysics.DT_SECONDS;
                suppliedTime += suppliedAdvance;
            }
            return (float) (suppliedTime - suppliedAdvance * (1.0f - EntityWetnessPhysics.clamp01(partial)));
        }

        TrackedEntity(UUID uuid) {
            this.uuid = uuid;
            this.seed = hashSeed(uuid);
        }
    }
}
