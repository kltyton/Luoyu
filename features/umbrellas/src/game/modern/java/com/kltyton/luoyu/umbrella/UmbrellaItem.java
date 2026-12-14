package com.kltyton.luoyu.umbrella;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class UmbrellaItem extends Item {
    public UmbrellaItem(String name) {
        super(new Properties().stacksTo(1).setId(ResourceKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath(Umbrellas.ID, name))));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!level.isClientSide()) UmbrellaState.toggle(stack);
        return InteractionResult.SUCCESS;
    }
}
