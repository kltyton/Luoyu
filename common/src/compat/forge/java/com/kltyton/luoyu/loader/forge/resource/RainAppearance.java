package com.kltyton.luoyu.loader.forge.resource;

import com.kltyton.luoyu.BuildInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;

public final class RainAppearance {
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var root = ModList.get().getModFileById(BuildInfo.MOD_ID).getFile().findResource("resourcepacks", "rain_appearance");
        event.addRepositorySource(consumer -> {
            var pack = Pack.readMetaAndCreate(BuildInfo.MOD_ID + ":rain_appearance",
                    Component.translatable("pack.luoyu.rain_appearance"), false,
                    id -> new PathPackResources(id, root, true), PackType.CLIENT_RESOURCES,
                    Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack == null) throw new IllegalStateException("Missing Luoyu weather resources in " + root);
            consumer.accept(pack);
        });
    }
}
