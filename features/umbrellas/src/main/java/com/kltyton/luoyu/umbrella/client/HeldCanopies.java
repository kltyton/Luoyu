package com.kltyton.luoyu.umbrella.client;

import com.kltyton.luoyu.api.LuoyuWaterApi;
import com.kltyton.luoyu.api.WaterCanopy;
import com.kltyton.luoyu.umbrella.UmbrellaItem;
import com.kltyton.luoyu.umbrella.UmbrellaState;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Client-only adapter. All state comes from the actual stack synchronized by Minecraft. */
public final class HeldCanopies implements LuoyuWaterApi.CanopySource {
    private static final HeldCanopies INSTANCE = new HeldCanopies();
    public static void install() { LuoyuWaterApi.registerCanopySource(INSTANCE); }

    @Override
    public void collectCanopies(Consumer<WaterCanopy> sink) {
        var client = Minecraft.getInstance();
        var camera = client.getCameraEntity();
        if (camera == null || client.level == null) return;
        var area = new AABB(camera.blockPosition()).inflate(28);
        for (var entity : client.level.getEntitiesOfClass(LivingEntity.class, area,
                e -> !e.isSpectator() && (e.getMainHandItem().getItem() instanceof UmbrellaItem
                        || e.getOffhandItem().getItem() instanceof UmbrellaItem))) {
            int sign = entity.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            submit(sink, entity, entity.getMainHandItem(), sign);
            submit(sink, entity, entity.getOffhandItem(), -sign);
        }
    }

    private static void submit(Consumer<WaterCanopy> sink, LivingEntity holder, ItemStack stack, int arm) {
        if (!(stack.getItem() instanceof UmbrellaItem)) return;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean clear = id.getPath().equals("clear_umbrella");
        float angle = (float) Math.toRadians(holder.yBodyRot);
        double x = Math.cos(angle), z = Math.sin(angle);
        double side = arm * Math.min(0.39, 0.54 * holder.getBbWidth());
        // Match HumanoidModel's ITEM pose and walk phase. This same anchor drives
        // the moving rain collider and both render views, including the left hand.
        var walk = holder.walkAnimation;
        double rest = Math.PI / 10.0;
        double swing = Math.cos(walk.position() * 0.6662) * Math.min(1, walk.speed()) * 0.5 * arm;
        double carry = rest + swing;
        double forward = 0.055 + 0.54 * Math.sin(carry);
        double lift = 0.54 * (Math.cos(rest) - Math.cos(carry));
        var crown = holder.position().add(-side * x - forward * z, holder.getBbHeight() + (clear ? 0.49 : 0.405) + lift,
                -side * z + forward * x);
        sink.accept(new WaterCanopy(((long) holder.getId() << 1) | (arm < 0 ? 1 : 0),
                id.toString(), crown, angle, UmbrellaState.open(stack),
                clear ? 8 : 24, clear ? 0.81f : 0.87f, clear ? 0.47f : 0.32f,
                clear ? 0.97f : 0.14f, clear ? 0.015f : 0.21f,
                clear ? 0.026f : 0.004f, 12));
    }
}
