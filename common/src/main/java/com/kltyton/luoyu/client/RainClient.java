package com.kltyton.luoyu.client;

import com.kltyton.lumenfx.api.client.surface.EntitySurfaceOverlays;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceProfile;
import com.kltyton.lumenfx.api.client.surface.EntitySurfaceState;
import com.kltyton.lumenfx.api.client.surface.WorldSurfaceOverlay;
import com.kltyton.lumenfx.host.LumenMcCompat;
import com.kltyton.luoyu.api.LuoyuWaterApi.CanopySource;
import com.kltyton.luoyu.client.config.RainSettings;
import com.kltyton.luoyu.client.rain.BlockRainRegion;
import com.kltyton.luoyu.client.rain.EntityRainRunoff;
import com.kltyton.luoyu.client.rain.MovingCanopies;
import com.kltyton.luoyu.client.rain.RainContactFilm;
import com.kltyton.luoyu.client.rain.RainWaterRenderer;
import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import com.kltyton.luoyu.client.wetness.EntityWetnessTracker;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns all Luoyu rain, eave drip, glass streak, ripple, canopy, and weather-wetness simulation,
 * plugged into LumenFX exclusively through {@link WorldSurfaceOverlay}.
 */
public final class RainClient implements WorldSurfaceOverlay {
    private static final Logger LOG = LoggerFactory.getLogger("Luoyu");
    public static final RainClient INSTANCE = new RainClient();
    private final CopyOnWriteArrayList<CanopySource> canopySources = new CopyOnWriteArrayList<>();
    private volatile RainSettings settings = RainSettings.DEFAULT;
    private Path file;
    private @Nullable ClientLevel activeLevel;

    public static void initialize() {
        EntitySurfaceOverlays.registerWorldOverlay(INSTANCE);
    }

    public RainSettings settings() { return settings; }

    public void registerCanopySource(CanopySource source) {
        Objects.requireNonNull(source, "source");
        if (!canopySources.contains(source)) canopySources.add(source);
    }

    public void unregisterCanopySource(CanopySource source) {
        canopySources.remove(source);
    }

    public boolean emitDrop(Vec3 origin, Vec3 velocity, float radius) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread()) throw new IllegalStateException("Water must be emitted on the client thread");
        if (!Double.isFinite(origin.lengthSqr()) || !(velocity.lengthSqr() <= 1024) || velocity.y > 0
                || !(radius >= 0.0005f && radius <= 0.018f)) {
            throw new IllegalArgumentException("Expected a finite falling drop (0.0005..0.018 blocks, up to 32 blocks/s)");
        }
        var rain = BlockRainRegion.INSTANCE;
        return activeLevel != null && activeLevel == client.level && !client.isPaused()
                && rain.radius(activeLevel) > 0
                && origin.distanceToSqr(LumenMcCompat.mainCameraPosition()) <= 225
                && rain.emitDrop(origin, velocity, radius);
    }

    @Override
    public synchronized void onConfigReload(Path directory) {
        file = directory.resolve("luoyu/client.json");
        try {
            settings = RainSettings.read(file);
            LOG.info("Luoyu ready: quality={}, entityWetness={}, entityRunoff={}, eaveDrips={}, glassBeads={}, nearbyRain={}, splashes={}, waterRipples={}, canopies={}",
                    settings.quality().id(), settings.entityWetness(), settings.entityRunoff(),
                    settings.eaveDrips(), settings.glassBeads(), settings.nearbyRain(),
                    settings.splashes(), settings.waterRipples(), settings.canopies());
        } catch (IOException | RuntimeException error) {
            LOG.warn("Keeping previous Luoyu settings. Cannot load {}", file, error);
        }
    }

    public boolean change(UnaryOperator<RainSettings> action) {
        synchronized (this) {
            if (file == null) return false;
            try {
                RainSettings next = action.apply(settings);
                next.write(file);
                settings = next;
            } catch (IOException | RuntimeException error) {
                LOG.warn("Keeping previous Luoyu settings. Cannot save {}", file, error);
                return false;
            }
        }
        EntitySurfaceOverlays.refreshWorldOverlayFallback();
        return true;
    }

    @Override
    public boolean includeUnprofiledEntities() { return settings.entityWetness(); }

    @Override
    public void onClientTick(Minecraft client, boolean entitySurfacesEnabled) {
        ClientLevel level = client.level;
        if (level == null || client.isPaused()) return;
        activeLevel = level;

        RainSettings options = settings;
        var quality = options.quality();
        float supply = EntityWetnessPhysics.stormIntensity(level.getRainLevel(1.0f), level.getThunderLevel(1.0f));
        boolean blocksEnabled = options.blocks();
        int blockRadius = blocksEnabled ? Mth.clamp(quality.radius, 2, 14) : 0;
        float blockDensity = blocksEnabled ? Mth.clamp(quality.nearbyDrops * (0.46f + 0.54f * supply), 0.0f, 240.0f) : 0.0f;
        int splashCount = Mth.clamp(quality.splashCount, 0, 6);

        if (options.canopies()) {
            MovingCanopies.begin();
            for (CanopySource source : canopySources) {
                source.collectCanopies(MovingCanopies::submit);
            }
            MovingCanopies.finish(blockRadius > 0);
        } else {
            MovingCanopies.clear();
        }

        boolean entitiesActive = options.entityWetness() && !EntitySurfaceOverlays.isPolicyForcedOff()
                && (EntitySurfaceOverlays.hasAnyProfiles() || EntitySurfaceOverlays.hasStateProviders());
        boolean garments = entitiesActive && entitySurfacesEnabled && options.entityRunoff();
        if (entitiesActive) {
            EntityWetnessTracker.tick(client, supply, garments);
        } else {
            EntityWetnessTracker.clear();
        }

        boolean hasSky = level.dimensionType().hasSkyLight();
        RainContactFilm.INSTANCE.beginTick(level,
                blockRadius > 0 && hasSky && options.eaveDrips(),
                blockRadius > 0 && hasSky && options.glassBeads(),
                garments, LumenMcCompat.mainCameraPosition());
        EntityRainRunoff.INSTANCE.tick(level, garments, garments ? splashCount : 0,
                options.splashes(), options.waterRipples());
        BlockRainRegion.INSTANCE.tick(level, blocksEnabled ? supply : 0.0f, blockRadius, blockDensity,
                blocksEnabled ? splashCount : 0, options);
    }

    @Override
    public @Nullable EntitySurfaceState sampleBaseEntityState(Entity entity, float partialTick, double distanceToCameraSq) {
        return EntityWetnessTracker.sampleBase(entity, partialTick, distanceToCameraSq);
    }

    @Override
    public EntitySurfaceState finalizeEntityState(Entity entity, float partialTick,
                                                  EntitySurfaceState state, boolean authoredExposure) {
        return EntityWetnessTracker.finalizeState(entity, partialTick, state, authoredExposure);
    }

    @Override
    public void onEntitySurfaceObserved(ClientLevel level, Entity entity,
                                        EntitySurfaceProfile profile, EntitySurfaceState state) {
        EntityRainRunoff.INSTANCE.observe(level, entity, profile, state);
    }

    @Override
    public float[] entityContactPaths(int entityId) {
        return EntityRainRunoff.INSTANCE.contactPaths(entityId);
    }

    @Override
    public void onEntitySurfacesCleared() {
        EntityRainRunoff.INSTANCE.clear();
    }

    @Override
    public void onWorldClear() {
        MovingCanopies.clear();
        EntityWetnessTracker.clear();
        EntityRainRunoff.INSTANCE.clear();
        BlockRainRegion.INSTANCE.clear();
        RainContactFilm.INSTANCE.clear();
        activeLevel = null;
    }

    @Override
    public void onRendererClose() {
        RainWaterRenderer.INSTANCE.close();
    }

    @Override
    public void onRenderWorld(WorldRenderContext context) {
        RainWaterRenderer.INSTANCE.draw(context);
    }
}
