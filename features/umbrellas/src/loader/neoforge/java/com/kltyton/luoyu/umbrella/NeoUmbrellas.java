package com.kltyton.luoyu.umbrella;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Umbrellas.ID)
public final class NeoUmbrellas {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Umbrellas.ID);

    public NeoUmbrellas(IEventBus bus) {
        for (String name : Umbrellas.NAMES) ITEMS.register(name, () -> new UmbrellaItem(name));
        ITEMS.register(bus);
        bus.addListener(this::addToTools);
    }

    private void addToTools(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            ITEMS.getEntries().forEach(entry -> event.accept(entry.get()));
        }
    }
}
