package com.kltyton.luoyu.umbrella;

import net.fabricmc.api.ModInitializer;
import java.util.ArrayList;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FabricUmbrellas implements ModInitializer {
    @Override public void onInitialize() {
        var tools = new ArrayList<Item>();
        for (String name : Umbrellas.NAMES) {
            tools.add(Registry.register(BuiltInRegistries.ITEM, Umbrellas.ID + ":" + name, new UmbrellaItem(name)));
        }
        UmbrellaTab.register(tools);
    }
}
