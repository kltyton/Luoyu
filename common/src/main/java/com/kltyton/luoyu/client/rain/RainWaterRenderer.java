package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.api.client.surface.WorldSurfaceOverlay.WorldRenderContext;
import com.kltyton.lumenfx.gpu.LumenGpu;
import com.kltyton.lumenfx.gpu.buffer.LumenGpuBuffer;
import com.kltyton.lumenfx.gpu.buffer.LumenGpuBufferSlice;
import com.kltyton.lumenfx.gpu.pipeline.LumenBindGroupLayout;
import com.kltyton.lumenfx.gpu.pipeline.LumenBlendFunction;
import com.kltyton.lumenfx.gpu.pipeline.LumenColorTargetState;
import com.kltyton.lumenfx.gpu.pipeline.LumenPrimitiveTopology;
import com.kltyton.lumenfx.gpu.pipeline.LumenRenderPipeline;
import com.kltyton.lumenfx.gpu.pipeline.LumenUniformType;
import com.kltyton.lumenfx.gpu.pipeline.LumenVertexFormat;
import com.kltyton.lumenfx.gpu.texture.LumenFilterMode;
import com.kltyton.lumenfx.gpu.texture.LumenGpuFormat;
import com.kltyton.luoyu.client.RainClient;
import com.kltyton.luoyu.client.wetness.EntityWetnessPhysics;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/** Draws block films, roof drips, moving canopies, and entity runoff through LumenFX's GPU backend. */
public final class RainWaterRenderer implements AutoCloseable {
    public static final RainWaterRenderer INSTANCE = new RainWaterRenderer();
    private static final String PARAMETERS = "BlockRainView";
    private static final String DEPTH = "RainSceneDepth";
    private static final String COLOR = "RainSceneColor";
    private static final LumenVertexFormat FORMAT = LumenVertexFormat.builder(1)
            .addAttribute("RainOrigin", LumenGpuFormat.RGB32_FLOAT)
            .addAttribute("RainExtent", LumenGpuFormat.RG32_FLOAT)
            .addAttribute("RainSurface", LumenGpuFormat.RGB32_FLOAT)
            .addAttribute("RainMotion", LumenGpuFormat.RGB32_FLOAT).build();

    private final EnumMap<LumenGpuFormat, LumenRenderPipeline> pipelines = new EnumMap<>(LumenGpuFormat.class);
    private final Matrix4f worldToClip = new Matrix4f();
    private final CanopyRenderer canopies = new CanopyRenderer();
    private @Nullable ByteBuffer staging;
    private BlockPos center = BlockPos.ZERO;
    private long uploaded = -1;
    private int instanceCount;
    private int airStart, airCount, airLayers;
    private @Nullable LumenGpuBuffer vertices;

    public void draw(WorldRenderContext context) {
        var level = context.level();
        var rain = BlockRainRegion.INSTANCE;
        var film = RainContactFilm.INSTANCE;
        var runoff = EntityRainRunoff.INSTANCE;
        var options = RainClient.INSTANCE.settings();
        boolean showRain = options.nearbyRain();
        int radius = rain.radius(level);
        boolean canopied = options.canopies() && !MovingCanopies.ACTIVE.isEmpty();
        int capacity = film.size(level) + runoff.instanceCapacity(level) + (canopied ? MovingCanopies.count() : 0)
                + (radius > 0 ? rain.drops.capacity() + (showRain ? rain.air.capacity() : 0) : 0);
        if (capacity == 0 && !canopied) return;

        var camera = context.cameraPosition();
        if (uploaded != film.revision() || vertices == null) {
            center = BlockPos.containing(camera.x, camera.y, camera.z);
            int bytes = Math.max(1, capacity) * FORMAT.getVertexSize();
            if (staging == null || staging.capacity() < bytes) {
                if (staging != null) MemoryUtil.memFree(staging);
                int size = Math.max(8192, Integer.highestOneBit(bytes - 1) << 1);
                staging = MemoryUtil.memAlloc(size).order(ByteOrder.nativeOrder());
                context.releaseAtFrameEnd(vertices);
                vertices = LumenGpu.getDevice().createBuffer(() -> "Luoyu live rain contacts",
                        LumenGpuBuffer.USAGE_VERTEX | LumenGpuBuffer.USAGE_COPY_DST, size);
            }
            var batch = new RainDropBatch(staging.clear(), center);
            film.write(batch);
            if (canopied) MovingCanopies.write(batch);
            if (runoff.instanceCapacity(level) > 0) runoff.drops.emit(batch, showRain);
            airStart = staging.position() / FORMAT.getVertexSize();
            airCount = radius > 0 && showRain ? rain.air.capacity() : 0;
            airLayers = rain.air.layers();
            if (radius > 0) {
                if (showRain) rain.air.emit(batch);
                rain.drops.emit(batch, showRain);
            }
            staging.flip();
            instanceCount = staging.remaining() / FORMAT.getVertexSize();
            if (instanceCount != 0) {
                LumenGpu.getDevice().createCommandEncoder().writeToBuffer(vertices.slice(0, staging.remaining()), staging);
            }
            uploaded = film.revision();
        }
        if (instanceCount == 0 && !canopied) return;

        var target = context.target();
        var color = target.getColorTextureView();
        var depth = target.getDepthTextureView();
        if (color == null || depth == null) return;
        var projection = context.projection();
        if (projection.m00() == 0 || projection.m11() == 0) return;

        var device = LumenGpu.getDevice();
        var encoder = device.createCommandEncoder();
        float eyeX = (float) (camera.x - center.getX());
        float eyeY = (float) (camera.y - center.getY());
        float eyeZ = (float) (camera.z - center.getZ());
        worldToClip.set(projection).mul(context.modelView()).translate(-eyeX, -eyeY, -eyeZ);

        float partial = context.partialTick();
        int alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        LumenGpuBufferSlice parameters;
        try (var allocation = encoder.transientMemory().allocateGpuMapped(128, alignment, LumenGpuBuffer.USAGE_UNIFORM)) {
            var data = allocation.data().order(ByteOrder.nativeOrder());
            worldToClip.get(0, data);
            data.position(64);
            data.putFloat(eyeX).putFloat(eyeY).putFloat(eyeZ).putFloat(partial);
            data.putFloat(projection.m22()).putFloat(projection.m23()).putFloat(projection.m32()).putFloat(projection.m33());
            data.putFloat(EntityWetnessPhysics.DT_SECONDS)
                    .putFloat(((level.getGameTime() & 65535L) + partial) * EntityWetnessPhysics.DT_SECONDS)
                    .putFloat(0)
                    .putFloat(device.getDeviceInfo().isZZeroToOne() ? 1 : 0);
            float sky = 1.0f - Math.min(12, level.getSkyDarken()) / 15.0f;
            float pixelScale = 2.0f / (color.texture().getHeight(0) * Math.abs(projection.m11()));
            data.putFloat(sky).putFloat(context.hdrComposing() ? 1 : 0)
                    .putFloat(radius == 0 ? 12 : radius).putFloat(pixelScale);
            parameters = allocation.slice();
        }
        if (canopied) canopies.draw(center, parameters, color, depth, partial, projection.m22() >= 0);
        if (instanceCount == 0) return;
        var refracted = context.copySceneColor(encoder);
        if (refracted == null) return;
        try (var pass = encoder.createRenderPass(() -> "Luoyu rain water", color, Optional.empty())) {
            pass.setPipeline(pipelines.computeIfAbsent(color.texture().getFormat(), RainWaterRenderer::pipeline));
            pass.setUniform(PARAMETERS, parameters);
            pass.bindTexture(DEPTH, depth, LumenGpu.getSamplerCache().getClampToEdge(LumenFilterMode.NEAREST));
            pass.bindTexture(COLOR, refracted, LumenGpu.getSamplerCache().getClampToEdge(LumenFilterMode.LINEAR));
            pass.setVertexBuffer(0, vertices.slice());
            // Keep the original translucent order: film and runoff, air, then collision drops.
            if (airCount == 0 || airLayers == 1) {
                pass.draw(6, instanceCount, 0, 0);
            } else {
                if (airStart > 0) pass.draw(6, airStart, 0, 0);
                pass.draw(6 * airLayers, airCount, 0, airStart);
                int afterAir = airStart + airCount;
                if (afterAir < instanceCount) pass.draw(6, instanceCount - afterAir, 0, afterAir);
            }
        }
    }

    private static LumenRenderPipeline pipeline(LumenGpuFormat format) {
        return LumenRenderPipeline.builder()
                .withLocation("luoyu:pipeline/surface/block_rain")
                .withVertexShader("luoyu:surface/block_rain").withFragmentShader("luoyu:surface/block_rain")
                .withBindGroupLayout(LumenBindGroupLayout.builder().withUniform(PARAMETERS, LumenUniformType.UNIFORM_BUFFER)
                        .withSampler(DEPTH).withSampler(COLOR).build())
                .withColorTargetState(new LumenColorTargetState(Optional.of(LumenBlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA), format, 7))
                .withVertexBinding(0, FORMAT).withCull(false).withPrimitiveTopology(LumenPrimitiveTopology.TRIANGLES)
                .build();
    }

    @Override
    public void close() {
        if (vertices != null) vertices.close();
        vertices = null;
        if (staging != null) MemoryUtil.memFree(staging);
        staging = null;
        instanceCount = 0;
        uploaded = -1;
        canopies.close();
        pipelines.clear();
    }
}
