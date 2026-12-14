package com.kltyton.luoyu.client.rain;

import com.kltyton.lumenfx.gpu.LumenGpu;
import com.kltyton.lumenfx.gpu.buffer.LumenGpuBuffer;
import com.kltyton.lumenfx.gpu.buffer.LumenGpuBufferSlice;
import com.kltyton.lumenfx.gpu.pipeline.LumenBindGroupLayout;
import com.kltyton.lumenfx.gpu.pipeline.LumenBlendFunction;
import com.kltyton.lumenfx.gpu.pipeline.LumenColorTargetState;
import com.kltyton.lumenfx.gpu.pipeline.LumenCompareOp;
import com.kltyton.lumenfx.gpu.pipeline.LumenDepthStencilState;
import com.kltyton.lumenfx.gpu.pipeline.LumenPrimitiveTopology;
import com.kltyton.lumenfx.gpu.pipeline.LumenRenderPipeline;
import com.kltyton.lumenfx.gpu.pipeline.LumenUniformType;
import com.kltyton.lumenfx.gpu.pipeline.LumenVertexFormat;
import com.kltyton.lumenfx.gpu.texture.LumenFilterMode;
import com.kltyton.lumenfx.gpu.texture.LumenGpuFormat;
import com.kltyton.lumenfx.gpu.texture.LumenGpuTextureView;
import com.mojang.logging.LogUtils;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/** Three authored poses in one persistent vertex buffer. Only the object transform changes per frame. */
final class CanopyRenderer implements AutoCloseable {
    private record Key(LumenGpuFormat format, boolean reverse, boolean membrane) { }
    private record Mesh(LumenGpuBuffer buffer, int rigid, int total, Identifier color, Identifier normal) { }
    private final Map<Identifier, Optional<Mesh>> meshes = new HashMap<>();
    private final Map<Key, LumenRenderPipeline> pipelines = new HashMap<>();
    private static final LumenVertexFormat FORMAT = LumenVertexFormat.builder()
            .addAttribute("Folded", LumenGpuFormat.RGB32_FLOAT)
            .addAttribute("Halfway", LumenGpuFormat.RGB32_FLOAT)
            .addAttribute("Unfurled", LumenGpuFormat.RGB32_FLOAT)
            .addAttribute("SurfaceUv", LumenGpuFormat.RGB32_FLOAT).build();

    private static Optional<Mesh> load(Identifier id) {
        var location = id.withPath("canopies/" + id.getPath() + ".lfc");
        try (var in = new DataInputStream(Minecraft.getInstance().getResourceManager().open(location))) {
            if (in.readInt() != 0x4c464331) throw new IOException("Expected LFC1");
            int total = in.readInt(), rigid = in.readInt();
            if (total <= 0 || rigid < 0 || rigid > total || total > 360000 || total % 3 != 0 || rigid % 3 != 0)
                throw new IOException("Invalid triangle range");
            int bytes = total * FORMAT.getVertexSize();
            byte[] raw = new byte[bytes];
            in.readFully(raw);
            if (in.read() != -1) throw new IOException("Unexpected trailing vertex data");
            var data = MemoryUtil.memAlloc(bytes);
            try {
                data.put(raw).flip();
                var device = LumenGpu.getDevice();
                var buffer = device.createBuffer(() -> "Canopy " + id,
                        LumenGpuBuffer.USAGE_VERTEX | LumenGpuBuffer.USAGE_COPY_DST, bytes);
                device.createCommandEncoder().writeToBuffer(buffer.slice(), data);
                String texture = "textures/canopy/" + id.getPath();
                return Optional.of(new Mesh(buffer, rigid, total, id.withPath(texture + ".png"),
                        id.withPath(texture + "_n.png")));
            } finally {
                MemoryUtil.memFree(data);
            }
        } catch (IOException e) {
            LogUtils.getLogger().error("Cannot read canopy mesh {}", location, e);
            return Optional.empty();
        }
    }

    void draw(BlockPos center, LumenGpuBufferSlice view, LumenGpuTextureView color, LumenGpuTextureView depth,
              float partial, boolean reverse) {
        var device = LumenGpu.getDevice();
        int alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        var textures = Minecraft.getInstance().getTextureManager();
        var nearest = LumenGpu.getSamplerCache().getClampToEdge(LumenFilterMode.NEAREST);
        for (var cloth : MovingCanopies.ACTIVE.values()) {
            var pose = cloth.pose;
            var mesh = meshes.computeIfAbsent(Identifier.parse(pose.model()), CanopyRenderer::load).orElse(null);
            if (mesh == null) continue;
            var fabric = LumenGpu.mcTextureView(textures.getTexture(mesh.color));
            var bump = LumenGpu.mcTextureView(textures.getTexture(mesh.normal));
            var encoder = device.createCommandEncoder();
            var origin = cloth.previous.crown().lerp(pose.crown(), partial);
            float delta = pose.yaw() - cloth.previous.yaw();
            double angle = cloth.previous.yaw() + partial * Math.atan2(Math.sin(delta), Math.cos(delta));
            LumenGpuBufferSlice local;
            try (var allocation = encoder.transientMemory().allocateGpuMapped(32, alignment, LumenGpuBuffer.USAGE_UNIFORM)) {
                allocation.data().order(ByteOrder.nativeOrder()).putFloat((float) (origin.x - center.getX()))
                        .putFloat((float) (origin.y - center.getY())).putFloat((float) (origin.z - center.getZ()))
                        .putFloat(cloth.last + (cloth.open - cloth.last) * partial)
                        .putFloat((float) Math.cos(angle)).putFloat((float) Math.sin(angle))
                        .putFloat(cloth.wet).putFloat(pose.permeability());
                local = allocation.slice();
            }
            try (var pass = encoder.createRenderPass(() -> "Luoyu moving catchment", color,
                    Optional.empty(), depth, OptionalDouble.empty())) {
                for (int part = 0; part <= 1; part++) {
                    int first = part == 0 ? 0 : mesh.rigid;
                    int end = part == 0 ? mesh.rigid : mesh.total;
                    if (end == first) continue;
                    var key = new Key(color.texture().getFormat(), reverse, part == 1);
                    pass.setPipeline(pipelines.computeIfAbsent(key, CanopyRenderer::pipeline));
                    pass.setUniform("BlockRainView", view);
                    pass.setUniform("CanopyPose", local);
                    pass.bindTexture("CanopyColor", fabric, nearest);
                    pass.bindTexture("CanopyNormal", bump, nearest);
                    pass.setVertexBuffer(0, mesh.buffer.slice());
                    pass.draw(end - first, 1, first, 0);
                }
            }
        }
    }

    private static LumenRenderPipeline pipeline(Key key) {
        return LumenRenderPipeline.builder()
                .withLocation("luoyu:pipeline/surface/canopy_" + (key.membrane ? "film" : "solid"))
                .withVertexShader("luoyu:surface/canopy").withFragmentShader("luoyu:surface/canopy")
                .withBindGroupLayout(LumenBindGroupLayout.builder()
                        .withUniform("BlockRainView", LumenUniformType.UNIFORM_BUFFER)
                        .withUniform("CanopyPose", LumenUniformType.UNIFORM_BUFFER)
                        .withSampler("CanopyColor").withSampler("CanopyNormal").build())
                .withColorTargetState(new LumenColorTargetState(Optional.of(LumenBlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA), key.format, 7))
                .withDepthStencilState(new LumenDepthStencilState(key.reverse ? LumenCompareOp.GREATER_THAN_OR_EQUAL
                        : LumenCompareOp.LESS_THAN_OR_EQUAL, !key.membrane))
                .withVertexBinding(0, FORMAT).withCull(false).withPrimitiveTopology(LumenPrimitiveTopology.TRIANGLES)
                .build();
    }

    @Override
    public void close() {
        meshes.values().forEach(m -> m.ifPresent(mesh -> mesh.buffer.close()));
        meshes.clear();
        pipelines.clear();
    }
}
