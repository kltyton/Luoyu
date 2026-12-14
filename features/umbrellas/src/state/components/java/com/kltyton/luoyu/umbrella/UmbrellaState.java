package com.kltyton.luoyu.umbrella;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class UmbrellaState {
    private static final String OPEN = "luoyu_open";
    public static boolean open(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(OPEN);
    }
    public static void toggle(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (tag.contains(OPEN)) tag.remove(OPEN);
            else tag.putBoolean(OPEN, true);
        });
    }
}
