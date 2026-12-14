package com.kltyton.luoyu.umbrella;

import net.minecraft.world.item.ItemStack;

public final class UmbrellaState {
    private static final String OPEN = "luoyu_open";
    public static boolean open(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.contains(OPEN);
    }
    public static void toggle(ItemStack stack) {
        if (open(stack)) stack.removeTagKey(OPEN);
        else stack.getOrCreateTag().putBoolean(OPEN, true);
    }
}
