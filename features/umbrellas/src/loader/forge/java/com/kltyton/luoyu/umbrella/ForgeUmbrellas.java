package com.kltyton.luoyu.umbrella;

import com.kltyton.luoyu.umbrella.client.HeldCanopies;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

@Mod(Umbrellas.ID)
public final class ForgeUmbrellas {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Umbrellas.ID);

    public ForgeUmbrellas() {
        for (String name : Umbrellas.NAMES) ITEMS.register(name, () -> new UmbrellaItem(name));
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::addToTools);
        if (FMLEnvironment.dist == Dist.CLIENT) Client.install();
    }

    private static final class Client {
        static void install() { HeldCanopies.install(); }
    }

    private void addToTools(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            ITEMS.getEntries().forEach(entry -> event.accept(entry.get()));
        }
    }
}
