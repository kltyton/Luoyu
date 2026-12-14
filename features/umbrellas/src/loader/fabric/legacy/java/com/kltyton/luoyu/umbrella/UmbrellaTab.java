package com.kltyton.luoyu.umbrella;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

final class UmbrellaTab {
    static void register(List<Item> items) {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> items.forEach(output::accept));
    }
}
