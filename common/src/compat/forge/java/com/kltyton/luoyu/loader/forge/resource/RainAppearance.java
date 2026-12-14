package com.kltyton.luoyu.loader.forge.resource;

import com.kltyton.luoyu.BuildInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;

/** Forge 47 can place the combined mod_resources pack below vanilla. Only rain needs a higher default. */
public final class RainAppearance {
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var root = ModList.get().getModFileById(BuildInfo.MOD_ID).getFile().findResource("builtin", "weather");
        event.addRepositorySource(consumer -> {
            // A required pack has a configurable position. Never rewrite the player's selected packs.
            var pack = Pack.readMetaAndCreate(BuildInfo.MOD_ID + ":weather", Component.literal("落雨 / Luoyu"), true,
                    id -> new PathPackResources(id, root, true), PackType.CLIENT_RESOURCES,
                    Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack == null) throw new IllegalStateException("Missing Luoyu weather resources in " + root);
            consumer.accept(pack);
        });
    }
}
