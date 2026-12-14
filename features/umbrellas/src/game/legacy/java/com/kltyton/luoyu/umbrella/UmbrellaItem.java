package com.kltyton.luoyu.umbrella;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class UmbrellaItem extends Item {
    public UmbrellaItem(String name) {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!level.isClientSide()) UmbrellaState.toggle(stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
